package com.eggetteluo.oasystem.attendance.entity

import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentScope
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentSource
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentStatus
import com.eggetteluo.oasystem.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

/**
 * 考勤调整记录
 *
 * 每条记录代表一次独立的考勤调整操作。
 */
@Entity
@Table(name = "att_attendance_adjustment")
class AttendanceAdjustmentEntity(

    /**
     * 关联的正式考勤记录 ID
     *
     * 员工提交申请时，正式考勤记录可能尚不存在，因此允许为空。
     */
    @Column(name = "attendance_record_id")
    var attendanceRecordId: UUID? = null,

    /**
     * 被调整考勤的员工 ID
     */
    @Column(name = "user_id", nullable = false)
    var userId: UUID = UUID(0L, 0L),

    /**
     * 被调整的考勤日期
     */
    @Column(name = "attendance_date", nullable = false)
    var attendanceDate: LocalDate = LocalDate.now(),

    /**
     * 本次调整范围
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "adjustment_scope", nullable = false, length = 20)
    var adjustmentScope: AttendanceAdjustmentScope = AttendanceAdjustmentScope.CHECK_IN,

    /**
     * 调整来源
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 30)
    var source: AttendanceAdjustmentSource = AttendanceAdjustmentSource.HR_MANUAL,

    /**
     * 调整处理状态
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    var status: AttendanceAdjustmentStatus = AttendanceAdjustmentStatus.PENDING,

    /**
     * 调整前上班时间
     */
    @Column(name = "before_check_in_at")
    var beforeCheckInAt: LocalDateTime? = null,

    /**
     * 调整前下班时间
     */
    @Column(name = "before_check_out_at")
    var beforeCheckOutAt: LocalDateTime? = null,

    /**
     * 调整后上班时间
     */
    @Column(name = "after_check_in_at")
    var afterCheckInAt: LocalDateTime? = null,

    /**
     * 调整后下班时间
     */
    @Column(name = "after_check_out_at")
    var afterCheckOutAt: LocalDateTime? = null,

    /**
     * 调整原因
     */
    @Column(name = "reason", nullable = false, length = 500)
    var reason: String = "",

    /**
     * 发起本次调整的用户 ID
     *
     * HR 直接调整时，发起人就是 HR。
     * 员工申请补卡时，发起人就是员工本人。
     */
    @Column(name = "initiator_id", nullable = false)
    var initiatorId: UUID = UUID(0L, 0L),

    /**
     * 部门负责人初审人 ID
     *
     * 补卡申请经部门负责人通过或驳回时写入，HR 直接调整时为空。
     */
    @Column(name = "first_reviewer_id")
    var firstReviewerId: UUID? = null,

    /**
     * 部门负责人初审时间
     */
    @Column(name = "first_reviewed_at")
    var firstReviewedAt: LocalDateTime? = null,

    /**
     * 实际处理人 ID
     *
     * HR 直接调整时为 HR；补卡申请终审通过或驳回时为终审人或初审驳回的部门负责人。
     * 员工申请待审批时为空。
     */
    @Column(name = "handled_by")
    var handledBy: UUID? = null,

    /**
     * 处理时间
     */
    @Column(name = "handled_at")
    var handledAt: LocalDateTime? = null,

    /**
     * 驳回原因
     */
    @Column(name = "reject_reason", length = 500)
    var rejectReason: String? = null

) : BaseEntity()