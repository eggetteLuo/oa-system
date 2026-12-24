package com.eggetteluo.oasystem.attendance.service

import com.eggetteluo.oasystem.attendance.config.AttendanceProperties
import com.eggetteluo.oasystem.attendance.dto.AttendancePendingQueryRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceRequestQueryRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceAdjustmentResponse
import com.eggetteluo.oasystem.attendance.dto.ReviewAttendanceRequest
import com.eggetteluo.oasystem.attendance.dto.SubmitAttendanceRequest
import com.eggetteluo.oasystem.attendance.entity.AttendanceAdjustmentEntity
import com.eggetteluo.oasystem.attendance.entity.AttendanceRecordEntity
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentScope
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentSource
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentStatus
import com.eggetteluo.oasystem.attendance.enums.CheckInStatus
import com.eggetteluo.oasystem.attendance.enums.CheckOutStatus
import com.eggetteluo.oasystem.attendance.mapper.AttendanceAdjustmentMapper
import com.eggetteluo.oasystem.attendance.repository.AttendanceAdjustmentRepository
import com.eggetteluo.oasystem.attendance.repository.AttendanceRepository
import com.eggetteluo.oasystem.attendance.specification.AttendanceAdjustmentSpecifications
import com.eggetteluo.oasystem.auth.principal.LoginUserPrincipal
import com.eggetteluo.oasystem.common.exception.BusinessException
import com.eggetteluo.oasystem.common.response.PageResponse
import com.eggetteluo.oasystem.department.repository.DepartmentRepository
import com.eggetteluo.oasystem.user.entity.UserEntity
import com.eggetteluo.oasystem.user.enums.UserStatus
import com.eggetteluo.oasystem.user.repository.UserRepository
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.data.repository.findByIdOrNull
import org.springframework.security.authentication.AnonymousAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

/**
 * 员工补卡申请服务
 *
 * 补卡申请采用两级审批流程：
 * 1. 员工提交申请，状态为 PENDING，等待申请人所在部门负责人（以部门 leaderId 为准）初审；
 * 2. 部门负责人初审通过后状态变为 PENDING_HR，等待 HR 终审；驳回则直接变为 REJECTED；
 * 3. HR 终审通过后状态变为 APPROVED，并将系统配置的上下班时间写入考勤记录重新计算状态；驳回变为 REJECTED。
 *
 * 员工可在终审完成前撤销自己的申请，状态变为 CANCELLED。
 */
@Service
class AttendanceRequestService(
    private val attendanceRepository: AttendanceRepository,
    private val attendanceAdjustmentRepository: AttendanceAdjustmentRepository,
    private val userRepository: UserRepository,
    private val departmentRepository: DepartmentRepository,
    private val attendanceStatusCalculator: AttendanceStatusCalculator,
    private val attendanceProperties: AttendanceProperties
) {

    /**
     * 员工提交补卡申请
     *
     * 仅允许针对今天之前的工作日提交；同一员工同一考勤日期存在待审批申请时禁止重复提交。
     */
    @Transactional
    fun submit(request: SubmitAttendanceRequest): AttendanceAdjustmentResponse {
        val userId = getCurrentUserId()
        val today = LocalDate.now()
        val attendanceDate = request.attendanceDate

        // 锁定当前用户，串行化同一用户的并发提交，避免重复申请
        val user = userRepository.findByIdForUpdate(userId)
            ?.takeIf { it.deletedAt == null && it.status == UserStatus.ACTIVE }
            ?: throw BusinessException(401, "用户不存在或已停用")

        // 只能补过去的工作日
        if (!attendanceDate.isBefore(today)) {
            throw BusinessException(400, "补卡申请只能针对今天之前的考勤日期")
        }

        ensureWorkingDay(attendanceDate)

        // 同一考勤日期已有待审批申请时禁止重复提交
        val pendingStatuses = listOf(
            AttendanceAdjustmentStatus.PENDING,
            AttendanceAdjustmentStatus.PENDING_HR
        )
        val hasPendingRequest = attendanceAdjustmentRepository
            .existsByUserIdAndAttendanceDateAndSourceAndStatusInAndDeletedAtIsNull(
                userId = userId,
                attendanceDate = attendanceDate,
                source = AttendanceAdjustmentSource.EMPLOYEE_REQUEST,
                statuses = pendingStatuses
            )

        if (hasPendingRequest) {
            throw BusinessException(409, "该日期已有待审批的补卡申请")
        }

        // 已存在的考勤记录作为调整前快照来源
        val existingRecord = attendanceRepository
            .findByUserIdAndAttendanceDateAndDeletedAtIsNull(
                userId = userId,
                attendanceDate = attendanceDate
            )

        // 补卡时间由系统上下班时间配置决定，员工无需传入
        val (afterCheckInAt, afterCheckOutAt) = resolveSystemWorkTimes(
            attendanceDate = attendanceDate,
            adjustmentScope = request.adjustmentScope
        )

        val adjustment = AttendanceAdjustmentEntity(
            attendanceRecordId = existingRecord?.id,
            userId = user.id!!,
            attendanceDate = attendanceDate,
            adjustmentScope = request.adjustmentScope,
            source = AttendanceAdjustmentSource.EMPLOYEE_REQUEST,
            status = AttendanceAdjustmentStatus.PENDING,
            beforeCheckInAt = existingRecord?.checkInAt,
            beforeCheckOutAt = existingRecord?.checkOutAt,
            afterCheckInAt = afterCheckInAt,
            afterCheckOutAt = afterCheckOutAt,
            reason = request.reason.trim(),
            initiatorId = userId
        )

        val saved = attendanceAdjustmentRepository.saveAndFlush(adjustment)

        return AttendanceAdjustmentMapper.toResponse(saved)
    }

    /**
     * 查询本人补卡申请列表
     */
    @Transactional(readOnly = true)
    fun getMyRequests(
        request: AttendanceRequestQueryRequest
    ): PageResponse<AttendanceAdjustmentResponse> {
        val userId = getCurrentUserId()

        val specification = AttendanceAdjustmentSpecifications.myRequests(
            userId = userId,
            request = request
        )

        val pageable = PageRequest.of(
            request.page,
            request.size,
            Sort.by(
                Sort.Order.desc("createdAt"),
                Sort.Order.desc("id")
            )
        )

        val page = attendanceAdjustmentRepository.findAll(specification, pageable)

        return PageResponse.from(page.map { AttendanceAdjustmentMapper.toResponse(it) })
    }

    /**
     * 查询本人补卡申请详情
     *
     * 只能查看自己提交的申请，否则按不存在处理。
     */
    @Transactional(readOnly = true)
    fun getMyRequestDetail(requestId: UUID): AttendanceAdjustmentResponse {
        val userId = getCurrentUserId()
        val adjustment = getAdjustment(requestId)

        if (adjustment.initiatorId != userId) {
            throw BusinessException(404, "补卡申请不存在")
        }

        return AttendanceAdjustmentMapper.toResponse(adjustment)
    }

    /**
     * 撤销本人待审批的补卡申请
     *
     * 仅申请人本人可撤销，且只能撤销尚未终审的申请（PENDING 或 PENDING_HR）。
     */
    @Transactional
    fun cancel(requestId: UUID): AttendanceAdjustmentResponse {
        val userId = getCurrentUserId()
        val adjustment = getLockedAdjustment(requestId)

        if (adjustment.source != AttendanceAdjustmentSource.EMPLOYEE_REQUEST) {
            throw BusinessException(400, "仅补卡申请支持撤销")
        }

        if (adjustment.initiatorId != userId) {
            throw BusinessException(403, "只能撤销自己的补卡申请")
        }

        if (adjustment.status != AttendanceAdjustmentStatus.PENDING &&
            adjustment.status != AttendanceAdjustmentStatus.PENDING_HR
        ) {
            throw BusinessException(409, "当前申请状态不可撤销")
        }

        adjustment.status = AttendanceAdjustmentStatus.CANCELLED

        val saved = attendanceAdjustmentRepository.saveAndFlush(adjustment)

        return AttendanceAdjustmentMapper.toResponse(saved)
    }

    /**
     * 分页查询待部门负责人初审的补卡申请
     *
     * 只返回当前用户作为部门负责人（leaderId）所负责部门员工的待初审申请；
     * 是否为负责人只看部门数据关系，不看角色或权限。
     */
    @Transactional(readOnly = true)
    fun getPendingManagerRequests(
        request: AttendancePendingQueryRequest
    ): PageResponse<AttendanceAdjustmentResponse> {
        val operatorId = getCurrentUserId()

        // 当前用户负责的部门；不负责任何部门时范围为空
        val ledDepartmentIds = departmentRepository.findAllByLeaderId(operatorId)
            .mapNotNull { it.id }

        val applicantIds: Collection<UUID> = if (ledDepartmentIds.isEmpty()) {
            emptyList()
        } else {
            userRepository.findAllByDepartmentIdInAndDeletedAtIsNull(ledDepartmentIds)
                .mapNotNull { it.id }
        }

        val specification = AttendanceAdjustmentSpecifications.pendingFirstReview(
            applicantIds = applicantIds,
            request = request
        )

        return searchPending(specification, request.page, request.size)
    }

    /**
     * 部门负责人初审补卡申请
     *
     * 仅申请人所在部门的负责人可处理，且不能审批自己的申请。
     */
    @Transactional
    fun managerReview(
        requestId: UUID,
        request: ReviewAttendanceRequest
    ): AttendanceAdjustmentResponse {
        val operatorId = getCurrentUserId()
        val now = LocalDateTime.now()
        val adjustment = getLockedAdjustment(requestId)

        ensureEmployeeRequest(adjustment)

        if (adjustment.status != AttendanceAdjustmentStatus.PENDING) {
            throw BusinessException(409, "当前申请不在待部门负责人初审状态")
        }

        ensureCanFirstReview(operatorId, adjustment.initiatorId)

        adjustment.firstReviewerId = operatorId
        adjustment.firstReviewedAt = now

        if (request.approved) {
            // 初审通过，流转到 HR 终审
            adjustment.status = AttendanceAdjustmentStatus.PENDING_HR
            adjustment.rejectReason = null
        } else {
            // 初审驳回，流程结束
            adjustment.status = AttendanceAdjustmentStatus.REJECTED
            adjustment.rejectReason = requireRejectReason(request)
            adjustment.handledBy = operatorId
            adjustment.handledAt = now
        }

        val saved = attendanceAdjustmentRepository.saveAndFlush(adjustment)

        return AttendanceAdjustmentMapper.toResponse(saved)
    }

    /**
     * 分页查询待 HR 终审的补卡申请
     */
    @Transactional(readOnly = true)
    fun getPendingHrRequests(
        request: AttendancePendingQueryRequest
    ): PageResponse<AttendanceAdjustmentResponse> {
        val specification = AttendanceAdjustmentSpecifications.pendingFinalReview(request)

        return searchPending(specification, request.page, request.size)
    }

    /**
     * HR 终审补卡申请
     *
     * 终审通过后将补卡时间写入考勤记录并重新计算考勤状态；
     * 终审驳回仅更新申请状态，不改动考勤记录。
     */
    @Transactional
    fun hrReview(
        requestId: UUID,
        request: ReviewAttendanceRequest
    ): AttendanceAdjustmentResponse {
        val operatorId = getCurrentUserId()
        val now = LocalDateTime.now()
        val adjustment = getLockedAdjustment(requestId)

        ensureEmployeeRequest(adjustment)

        if (adjustment.status != AttendanceAdjustmentStatus.PENDING_HR) {
            throw BusinessException(409, "当前申请不在待 HR 终审状态")
        }

        if (adjustment.initiatorId == operatorId) {
            throw BusinessException(403, "不能审批自己的补卡申请")
        }

        if (request.approved) {
            applyApprovedAdjustment(adjustment)
            adjustment.status = AttendanceAdjustmentStatus.APPROVED
            adjustment.rejectReason = null
        } else {
            adjustment.status = AttendanceAdjustmentStatus.REJECTED
            adjustment.rejectReason = requireRejectReason(request)
        }

        adjustment.handledBy = operatorId
        adjustment.handledAt = now

        val saved = attendanceAdjustmentRepository.saveAndFlush(adjustment)

        return AttendanceAdjustmentMapper.toResponse(saved)
    }

    /**
     * 执行分页查询并按创建时间倒序、ID 倒序返回
     */
    private fun searchPending(
        specification: org.springframework.data.jpa.domain.Specification<AttendanceAdjustmentEntity>,
        page: Int,
        size: Int
    ): PageResponse<AttendanceAdjustmentResponse> {
        val pageable = PageRequest.of(
            page,
            size,
            Sort.by(
                Sort.Order.desc("createdAt"),
                Sort.Order.desc("id")
            )
        )

        val result = attendanceAdjustmentRepository.findAll(specification, pageable)

        return PageResponse.from(result.map { AttendanceAdjustmentMapper.toResponse(it) })
    }

    /**
     * 按系统配置的上下班时间生成补卡后的上下班时间
     */
    private fun resolveSystemWorkTimes(
        attendanceDate: LocalDate,
        adjustmentScope: AttendanceAdjustmentScope
    ): Pair<LocalDateTime?, LocalDateTime?> {
        val checkInAt = attendanceDate.atTime(attendanceProperties.workStart)
        val checkOutAt = attendanceDate.atTime(attendanceProperties.workEnd)

        return when (adjustmentScope) {
            AttendanceAdjustmentScope.CHECK_IN -> checkInAt to null
            AttendanceAdjustmentScope.CHECK_OUT -> null to checkOutAt
            AttendanceAdjustmentScope.BOTH -> checkInAt to checkOutAt
        }
    }

    /**
     * 将终审通过的补卡时间写入考勤记录
     *
     * 使用悲观锁锁定考勤记录，避免与其他打卡或调整操作并发冲突。
     */
    private fun applyApprovedAdjustment(adjustment: AttendanceAdjustmentEntity) {
        val record = attendanceRepository.findForUpdate(
            userId = adjustment.userId,
            attendanceDate = adjustment.attendanceDate
        ) ?: AttendanceRecordEntity(
            userId = adjustment.userId,
            attendanceDate = adjustment.attendanceDate
        )

        val isNewRecord = record.id == null

        // 记录生效前的实际考勤快照
        adjustment.beforeCheckInAt = record.checkInAt
        adjustment.beforeCheckOutAt = record.checkOutAt

        when (adjustment.adjustmentScope) {
            AttendanceAdjustmentScope.CHECK_IN -> {
                val checkInAt = adjustment.afterCheckInAt
                    ?: throw BusinessException(400, "补卡申请缺少上班时间")

                applyCheckIn(record, checkInAt)

                // 历史日期新建记录时，未调整的一侧视为缺卡
                if (isNewRecord &&
                    adjustment.attendanceDate.isBefore(LocalDate.now()) &&
                    record.checkOutStatus == null
                ) {
                    record.checkOutStatus = CheckOutStatus.MISSING
                }
            }

            AttendanceAdjustmentScope.CHECK_OUT -> {
                val checkOutAt = adjustment.afterCheckOutAt
                    ?: throw BusinessException(400, "补卡申请缺少下班时间")

                applyCheckOut(record, checkOutAt)

                // 历史日期新建记录时，未调整的一侧视为缺卡
                if (isNewRecord &&
                    adjustment.attendanceDate.isBefore(LocalDate.now()) &&
                    record.checkInStatus == null
                ) {
                    record.checkInStatus = CheckInStatus.MISSING
                }
            }

            AttendanceAdjustmentScope.BOTH -> {
                val checkInAt = adjustment.afterCheckInAt
                    ?: throw BusinessException(400, "补卡申请缺少上班时间")
                val checkOutAt = adjustment.afterCheckOutAt
                    ?: throw BusinessException(400, "补卡申请缺少下班时间")

                applyCheckIn(record, checkInAt)
                applyCheckOut(record, checkOutAt)
            }
        }

        val savedRecord = attendanceRepository.saveAndFlush(record)
        adjustment.attendanceRecordId = savedRecord.id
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
     * 校验申请为员工补卡申请
     */
    private fun ensureEmployeeRequest(adjustment: AttendanceAdjustmentEntity) {
        if (adjustment.source != AttendanceAdjustmentSource.EMPLOYEE_REQUEST) {
            throw BusinessException(400, "仅补卡申请支持审批")
        }
    }

    /**
     * 校验当前用户可以初审指定申请
     *
     * 以申请人所属部门的 leaderId 为准：只有该部门的负责人可以初审；
     * 角色与权限信息不参与这一数据范围的判断；任何人都不能审批自己的申请。
     */
    private fun ensureCanFirstReview(operatorId: UUID, applicantId: UUID) {
        if (operatorId == applicantId) {
            throw BusinessException(403, "不能审批自己的补卡申请")
        }

        val applicant = getActiveUser(applicantId)
        val applicantDepartment = applicant.department
            ?: throw BusinessException(400, "申请人未归属任何部门，无法初审")

        if (applicantDepartment.leaderId != operatorId) {
            throw BusinessException(403, "仅申请人所在部门的负责人可初审补卡申请")
        }
    }

    /**
     * 获取驳回原因，必填校验已在 DTO 完成
     */
    private fun requireRejectReason(request: ReviewAttendanceRequest): String {
        return request.rejectReason?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: throw BusinessException(400, "驳回申请时必须填写驳回原因")
    }

    /**
     * 查询未软删除的调整记录
     */
    private fun getAdjustment(requestId: UUID): AttendanceAdjustmentEntity {
        return attendanceAdjustmentRepository.findByIdAndDeletedAtIsNull(requestId)
            ?: throw BusinessException(404, "补卡申请不存在")
    }

    /**
     * 加锁查询未软删除的调整记录
     */
    private fun getLockedAdjustment(requestId: UUID): AttendanceAdjustmentEntity {
        return attendanceAdjustmentRepository.findByIdAndDeletedAtIsNullForUpdate(requestId)
            ?: throw BusinessException(404, "补卡申请不存在")
    }

    /**
     * 查询未软删除的用户
     */
    private fun getActiveUser(userId: UUID): UserEntity {
        val user = userRepository.findByIdOrNull(userId)
            ?: throw BusinessException(404, "用户不存在")

        if (user.deletedAt != null) {
            throw BusinessException(404, "用户不存在")
        }

        return user
    }

    /**
     * 检查是否为工作日
     */
    private fun ensureWorkingDay(date: LocalDate) {
        if (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) {
            throw BusinessException(400, "该日期不是工作日，不能申请补卡")
        }
    }

    /**
     * 获取当前登录认证信息
     */
    private fun getCurrentAuthentication(): Authentication {
        val authentication = SecurityContextHolder.getContext().authentication

        if (authentication == null ||
            !authentication.isAuthenticated ||
            authentication is AnonymousAuthenticationToken
        ) {
            throw BusinessException(401, "用户尚未登录")
        }

        return authentication
    }

    /**
     * 获取当前用户Id
     */
    private fun getCurrentUserId(): UUID {
        val authentication = getCurrentAuthentication()

        val principal = authentication.principal as? LoginUserPrincipal
            ?: throw BusinessException(401, "无法获取当前用户信息")

        return principal.userId
    }

}
