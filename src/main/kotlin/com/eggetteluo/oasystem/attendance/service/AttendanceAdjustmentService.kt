package com.eggetteluo.oasystem.attendance.service

import com.eggetteluo.oasystem.attendance.dto.AdjustAttendanceRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceAdjustmentResponse
import com.eggetteluo.oasystem.attendance.entity.AttendanceAdjustmentEntity
import com.eggetteluo.oasystem.attendance.entity.AttendanceRecordEntity
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentScope
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentSource
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentStatus
import com.eggetteluo.oasystem.attendance.enums.CheckInStatus
import com.eggetteluo.oasystem.attendance.enums.CheckOutStatus
import com.eggetteluo.oasystem.attendance.repository.AttendanceAdjustmentRepository
import com.eggetteluo.oasystem.attendance.repository.AttendanceRepository
import com.eggetteluo.oasystem.auth.principal.LoginUserPrincipal
import com.eggetteluo.oasystem.common.exception.BusinessException
import com.eggetteluo.oasystem.user.repository.UserRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.security.authentication.AnonymousAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

/**
 * 考勤调整服务
 *
 * 当前仅支持 HR 手动修改员工考勤，不包含审批流程：
 * 修改考勤记录后立即生效，并写入一条已批准的调整记录用于留痕。
 */
@Service
class AttendanceAdjustmentService(
    private val attendanceRepository: AttendanceRepository,
    private val attendanceAdjustmentRepository: AttendanceAdjustmentRepository,
    private val userRepository: UserRepository,
    private val attendanceStatusCalculator: AttendanceStatusCalculator
) {

    /**
     * HR 手动调整指定员工某一天的考勤
     *
     * 若当天考勤记录不存在，会按调整内容新建一条记录；
     * 调整记录中的 before/after 时间为调整前后整条考勤记录的快照。
     */
    @Transactional
    fun hrAdjust(
        userId: UUID,
        request: AdjustAttendanceRequest
    ): AttendanceAdjustmentResponse {
        // 获取当前登录的 HR 用户 Id
        val operatorId = getCurrentUserId()

        // 校验员工存在且未被软删除
        val user = userRepository.findByIdOrNull(userId)
            ?: throw BusinessException(404, "员工不存在")

        if (user.deletedAt != null) {
            throw BusinessException(404, "员工不存在")
        }

        val attendanceDate = request.attendanceDate
        val today = LocalDate.now()
        val now = LocalDateTime.now()

        // 不允许调整未来日期
        if (attendanceDate.isAfter(today)) {
            throw BusinessException(400, "不能调整未来日期的考勤")
        }

        // 只允许调整工作日
        ensureWorkingDay(attendanceDate)

        // 校验调整范围与时间参数
        validateAdjustmentTimes(request, now)

        // 加锁查询当天考勤记录，避免与打卡操作并发冲突
        val existingRecord = attendanceRepository.findForUpdate(
            userId = userId,
            attendanceDate = attendanceDate
        )

        // 保存调整前的时间快照
        val beforeCheckInAt = existingRecord?.checkInAt
        val beforeCheckOutAt = existingRecord?.checkOutAt

        val record = existingRecord ?: AttendanceRecordEntity(
            userId = userId,
            attendanceDate = attendanceDate
        )

        // 按调整范围写入新时间并重新计算对应状态
        when (request.adjustmentScope) {
            AttendanceAdjustmentScope.CHECK_IN -> {
                applyCheckIn(record, request.checkInAt!!)

                // 历史日期新建记录时，未调整的一侧视为缺卡
                if (existingRecord == null &&
                    attendanceDate.isBefore(today) &&
                    record.checkOutStatus == null
                ) {
                    record.checkOutStatus = CheckOutStatus.MISSING
                }
            }

            AttendanceAdjustmentScope.CHECK_OUT -> {
                applyCheckOut(record, request.checkOutAt!!)

                // 历史日期新建记录时，未调整的一侧视为缺卡
                if (existingRecord == null &&
                    attendanceDate.isBefore(today) &&
                    record.checkInStatus == null
                ) {
                    record.checkInStatus = CheckInStatus.MISSING
                }
            }

            AttendanceAdjustmentScope.BOTH -> {
                applyCheckIn(record, request.checkInAt!!)
                applyCheckOut(record, request.checkOutAt!!)
            }
        }

        val savedRecord = attendanceRepository.saveAndFlush(record)

        // 写入调整记录，HR 手动调整视为已批准且立即生效
        val adjustment = AttendanceAdjustmentEntity(
            attendanceRecordId = savedRecord.id,
            userId = userId,
            attendanceDate = attendanceDate,
            adjustmentScope = request.adjustmentScope,
            source = AttendanceAdjustmentSource.HR_MANUAL,
            status = AttendanceAdjustmentStatus.APPROVED,
            beforeCheckInAt = beforeCheckInAt,
            beforeCheckOutAt = beforeCheckOutAt,
            afterCheckInAt = savedRecord.checkInAt,
            afterCheckOutAt = savedRecord.checkOutAt,
            reason = request.reason.trim(),
            initiatorId = operatorId,
            handledBy = operatorId,
            handledAt = now
        )

        val savedAdjustment = attendanceAdjustmentRepository.saveAndFlush(adjustment)

        return mapToResponse(savedAdjustment)
    }

    /**
     * 写入上班时间并重新计算上班状态
     */
    private fun applyCheckIn(
        record: AttendanceRecordEntity,
        checkInAt: LocalDateTime
    ) {
        val (status, lateMinutes) = attendanceStatusCalculator
            .calculateCheckInStatus(checkInAt.toLocalTime())

        record.checkInAt = checkInAt
        record.checkInStatus = status
        record.lateMinutes = lateMinutes
    }

    /**
     * 写入下班时间并重新计算下班状态
     */
    private fun applyCheckOut(
        record: AttendanceRecordEntity,
        checkOutAt: LocalDateTime
    ) {
        val (status, earlyLeaveMinutes) = attendanceStatusCalculator
            .calculateCheckOutStatus(checkOutAt.toLocalTime())

        record.checkOutAt = checkOutAt
        record.checkOutStatus = status
        record.earlyLeaveMinutes = earlyLeaveMinutes
    }

    /**
     * 校验调整范围与调整时间是否匹配
     */
    private fun validateAdjustmentTimes(
        request: AdjustAttendanceRequest,
        now: LocalDateTime
    ) {
        val checkInAt = request.checkInAt
        val checkOutAt = request.checkOutAt

        when (request.adjustmentScope) {
            AttendanceAdjustmentScope.CHECK_IN -> {
                if (checkInAt == null) {
                    throw BusinessException(400, "调整上班打卡时必须提供上班时间")
                }
                if (checkOutAt != null) {
                    throw BusinessException(400, "仅调整上班打卡时不能提供下班时间")
                }
                validateSingleTime(checkInAt, request.attendanceDate, "上班时间", now)
            }

            AttendanceAdjustmentScope.CHECK_OUT -> {
                if (checkOutAt == null) {
                    throw BusinessException(400, "调整下班打卡时必须提供下班时间")
                }
                if (checkInAt != null) {
                    throw BusinessException(400, "仅调整下班打卡时不能提供上班时间")
                }
                validateSingleTime(checkOutAt, request.attendanceDate, "下班时间", now)
            }

            AttendanceAdjustmentScope.BOTH -> {
                if (checkInAt == null || checkOutAt == null) {
                    throw BusinessException(400, "同时调整上下班打卡时必须同时提供上班时间和下班时间")
                }
                validateSingleTime(checkInAt, request.attendanceDate, "上班时间", now)
                validateSingleTime(checkOutAt, request.attendanceDate, "下班时间", now)

                if (!checkOutAt.isAfter(checkInAt)) {
                    throw BusinessException(400, "下班时间必须晚于上班时间")
                }
            }
        }
    }

    /**
     * 校验单个调整时间的日期归属和未来时间
     */
    private fun validateSingleTime(
        time: LocalDateTime,
        attendanceDate: LocalDate,
        label: String,
        now: LocalDateTime
    ) {
        if (time.toLocalDate() != attendanceDate) {
            throw BusinessException(400, "${label}的日期必须与考勤日期一致")
        }

        if (time.isAfter(now)) {
            throw BusinessException(400, "${label}不能晚于当前时间")
        }
    }

    /**
     * 检查是否为工作日
     */
    private fun ensureWorkingDay(date: LocalDate) {
        if (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) {
            throw BusinessException(400, "该日期不是工作日，不能调整考勤")
        }
    }

    /**
     * 获取当前用户Id
     */
    private fun getCurrentUserId(): UUID {
        val authentication = SecurityContextHolder.getContext().authentication

        if (authentication == null || !authentication.isAuthenticated || authentication is AnonymousAuthenticationToken) {
            throw BusinessException(401, "用户尚未登录")
        }

        val principal = authentication.principal as? LoginUserPrincipal
            ?: throw BusinessException(401, "无法获取当前用户信息")

        return principal.userId
    }

    /**
     * Entity 转 Response
     */
    private fun mapToResponse(
        adjustment: AttendanceAdjustmentEntity
    ): AttendanceAdjustmentResponse {
        return AttendanceAdjustmentResponse(
            id = adjustment.id!!,
            attendanceRecordId = adjustment.attendanceRecordId,
            userId = adjustment.userId,
            attendanceDate = adjustment.attendanceDate,
            adjustmentScope = adjustment.adjustmentScope,
            source = adjustment.source,
            status = adjustment.status,
            beforeCheckInAt = adjustment.beforeCheckInAt,
            beforeCheckOutAt = adjustment.beforeCheckOutAt,
            afterCheckInAt = adjustment.afterCheckInAt,
            afterCheckOutAt = adjustment.afterCheckOutAt,
            reason = adjustment.reason,
            initiatorId = adjustment.initiatorId,
            handledBy = adjustment.handledBy,
            handledAt = adjustment.handledAt,
            createdAt = adjustment.createdAt
        )
    }

}
