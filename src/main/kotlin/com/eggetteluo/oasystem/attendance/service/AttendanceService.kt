package com.eggetteluo.oasystem.attendance.service

import com.eggetteluo.oasystem.attendance.config.AttendanceProperties
import com.eggetteluo.oasystem.attendance.dto.AttendanceResponse
import com.eggetteluo.oasystem.attendance.entity.AttendanceRecordEntity
import com.eggetteluo.oasystem.attendance.enums.CheckInStatus
import com.eggetteluo.oasystem.attendance.enums.CheckOutStatus
import com.eggetteluo.oasystem.attendance.repository.AttendanceRepository
import com.eggetteluo.oasystem.auth.principal.LoginUserPrincipal
import com.eggetteluo.oasystem.common.exception.BusinessException
import com.eggetteluo.oasystem.common.response.PageResponse
import com.eggetteluo.oasystem.user.repository.UserRepository
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.data.repository.findByIdOrNull
import org.springframework.security.authentication.AnonymousAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

/**
 * 考勤服务
 */
@Service
class AttendanceService(
    private val attendanceRepository: AttendanceRepository,
    private val attendanceProperties: AttendanceProperties,
    private val userRepository: UserRepository,
    @Qualifier("attendanceClock") private val clock: Clock
) {

    /**
     * 签到
     */
    fun checkIn(): AttendanceResponse {
        // 获取当前用户Id
        val userId = getCurrentUserId()

        // 获取当前服务器时间
        val now = LocalDateTime.now(clock)
        val today = now.toLocalDate()

        // 检查是否为工作日
        ensureWorkingDay(today)

        // 查询当前记录并加锁
        val attendance = attendanceRepository.findForUpdate(
            userId = userId,
            attendanceDate = today
        )

        // 检查是否已经打卡上班
        if (attendance?.checkInAt != null) {
            throw BusinessException(409, "今日已完成上班打卡")
        }

        // 计算上班状态
        val (status, lateMinutes) = calculateCheckInStatus(
            now.toLocalTime()
        )

        // 如果没有记录则创建，有记录则更新
        val record = attendance ?: AttendanceRecordEntity(
            userId = userId,
            attendanceDate = today
        )

        record.checkInAt = now
        record.checkInStatus = status
        record.lateMinutes = lateMinutes

        val saved = attendanceRepository.saveAndFlush(record)

        return mapToResponse(saved)
    }

    /**
     * 签退
     */
    fun checkOut(): AttendanceResponse {
        // 获取当前用户Id
        val userId = getCurrentUserId()

        // 获取当前服务时间
        val now = LocalDateTime.now(clock)
        val today = now.toLocalDate()

        // 检查是否为工作日
        ensureWorkingDay(today)

        // 查询当前记录并加锁
        val attendance = attendanceRepository.findForUpdate(
            userId = userId,
            attendanceDate = today
        )

        // 检查上班打卡状态
        if (attendance?.checkInAt == null) {
            throw BusinessException(400, "请先完成上班打卡")
        }

        // 检查是否重复下班打卡
        if (attendance.checkOutAt != null) {
            throw BusinessException(409, "今日已经完成下班打卡")
        }

        // 计算下班状态
        val (status, earlyLeaveMinutes) = calculateCheckOutStatus(
            now.toLocalTime()
        )

        attendance.checkOutAt = now
        attendance.checkOutStatus = status
        attendance.earlyLeaveMinutes = earlyLeaveMinutes

        val saved = attendanceRepository.saveAndFlush(attendance)

        return mapToResponse(saved)
    }

    /**
     * 查询今日考勤
     */
    @Transactional(readOnly = true)
    fun getTodayAttendance(): AttendanceResponse? {
        val userId = getCurrentUserId()
        val today = LocalDate.now(clock)

        val attendance = attendanceRepository.findByUserIdAndAttendanceDateAndDeletedAtIsNull(
            userId = userId,
            attendanceDate = today
        )

        return attendance?.let { mapToResponse(it) }
    }

    /**
     * 分页查询指定用户的考勤记录
     */
    @Transactional(readOnly = true)
    fun getUserAttendanceHistory(
        userId: UUID,
        startDate: LocalDate?,
        endDate: LocalDate?,
        page: Int,
        size: Int
    ): PageResponse<AttendanceResponse> {
        // 检查员工是否存在
        val user = userRepository.findByIdOrNull(userId) ?: throw BusinessException(404, "用户不存在")

        // 排除已经软删除的用户
        if (user.deletedAt != null) {
            throw BusinessException(404, "用户不存在")
        }

        // 验证查询参数
        validateHistoryQuery(startDate, endDate, page, size)

        // 创建分页对象
        val pageable = PageRequest.of(page, size)

        // 执行分页查询
        val attendancePage = queryAttendanceHistory(
            userId = userId,
            startDate = startDate,
            endDate = endDate,
            pageable = pageable
        )

        return PageResponse.from(attendancePage.map { mapToResponse(it) })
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
     * 检查是否为工作日
     */
    private fun ensureWorkingDay(date: LocalDate) {
        if (date.dayOfWeek == DayOfWeek.SUNDAY || date.dayOfWeek == DayOfWeek.SATURDAY) {
            throw BusinessException(400, "今天不是工作日，无需打卡")
        }
    }

    /**
     * 计算上班考勤状态
     */
    private fun calculateCheckInStatus(
        checkInTime: LocalTime
    ): Pair<CheckInStatus, Int> {
        val deadline = attendanceProperties.workStart
            .plusMinutes(attendanceProperties.lateGraceMinutes)

        // 宽限时间内打卡，视为正常
        if (!checkInTime.isAfter(deadline)) {
            return CheckInStatus.NORMAL to 0
        }

        // 超过宽限时间，视为迟到
        val lateMinutes = calculateMinutesCeil(
            attendanceProperties.workStart,
            checkInTime
        )

        return CheckInStatus.LATE to lateMinutes
    }

    /**
     * 计算下班考勤状态
     */
    private fun calculateCheckOutStatus(
        checkOutTime: LocalTime
    ): Pair<CheckOutStatus, Int> {
        // 达到规定下班时间，视为正常
        if (!checkOutTime.isBefore(attendanceProperties.workEnd)) {
            return CheckOutStatus.NORMAL to 0
        }

        // 早于规定下班时间，视为早退
        val earlyLeaveMinutes = calculateMinutesCeil(
            checkOutTime,
            attendanceProperties.workEnd
        )

        return CheckOutStatus.EARLY_LEAVE to earlyLeaveMinutes
    }

    /**
     * 将时间差向上取整为分钟
     *
     * 例如：
     * 1 秒 -> 1 分钟
     * 60 秒 -> 1 分钟
     * 61 秒 -> 2 分钟
     */
    private fun calculateMinutesCeil(
        start: LocalTime,
        end: LocalTime
    ): Int {
        val seconds = Duration.between(start, end).seconds

        return ((seconds + 59) / 60)
            .toInt()
            .coerceAtLeast(0)
    }

    /**
     * 执行考勤分页查询
     */
    private fun queryAttendanceHistory(
        userId: UUID,
        startDate: LocalDate?,
        endDate: LocalDate?,
        pageable: Pageable
    ): Page<AttendanceRecordEntity> {
        return if (startDate != null && endDate != null) {
            attendanceRepository.findAllByUserIdAndAttendanceDateBetweenAndDeletedAtIsNullOrderByAttendanceDateDesc(
                userId = userId,
                startDate = startDate,
                endDate = endDate,
                pageable = pageable
            )
        } else {
            attendanceRepository.findAllByUserIdAndDeletedAtIsNullOrderByAttendanceDateDesc(
                userId = userId,
                pageable = pageable
            )
        }
    }

    /**
     * 验证考勤历史查询参数
     */
    private fun validateHistoryQuery(
        startDate: LocalDate?,
        endDate: LocalDate?,
        page: Int,
        size: Int
    ) {
        if (page < 0) {
            throw BusinessException(400, "页码不能小于 0")
        }

        if (size !in 1..100) {
            throw BusinessException(400, "每页记录数必须在 1 到 100 之间")
        }

        if ((startDate == null) != (endDate == null)) {
            throw BusinessException(400, "开始日期和结束日期必须同时提供")
        }

        if (startDate != null && startDate.isAfter(endDate)) {
            throw BusinessException(400, "开始日期不能晚于结束日期")
        }
    }

    /**
     * Entity 转 Response
     */
    private fun mapToResponse(
        attendance: AttendanceRecordEntity
    ): AttendanceResponse {
        return AttendanceResponse(
            id = attendance.id!!,
            userId = attendance.userId,
            attendanceDate = attendance.attendanceDate,
            checkInAt = attendance.checkInAt,
            checkOutAt = attendance.checkOutAt,
            checkInStatus = attendance.checkInStatus,
            checkOutStatus = attendance.checkOutStatus,
            lateMinutes = attendance.lateMinutes,
            earlyLeaveMinutes = attendance.earlyLeaveMinutes
        )
    }

}