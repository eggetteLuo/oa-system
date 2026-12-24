package com.eggetteluo.oasystem.attendance.dto

import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentScope
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentSource
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

/**
 * 考勤调整记录响应
 *
 * 调整前后时间均为调整当时整条考勤记录的快照。
 */
data class AttendanceAdjustmentResponse(

    /**
     * 调整记录 ID
     */
    val id: UUID,

    /**
     * 关联的考勤记录 ID
     */
    val attendanceRecordId: UUID?,

    /**
     * 被调整考勤的员工 ID
     */
    val userId: UUID,

    /**
     * 被调整的考勤日期
     */
    val attendanceDate: LocalDate,

    /**
     * 本次调整范围
     */
    val adjustmentScope: AttendanceAdjustmentScope,

    /**
     * 调整来源
     */
    val source: AttendanceAdjustmentSource,

    /**
     * 调整处理状态
     */
    val status: AttendanceAdjustmentStatus,

    /**
     * 调整前上班时间
     */
    val beforeCheckInAt: LocalDateTime?,

    /**
     * 调整前下班时间
     */
    val beforeCheckOutAt: LocalDateTime?,

    /**
     * 调整后上班时间
     */
    val afterCheckInAt: LocalDateTime?,

    /**
     * 调整后下班时间
     */
    val afterCheckOutAt: LocalDateTime?,

    /**
     * 调整原因
     */
    val reason: String,

    /**
     * 发起本次调整的用户 ID
     */
    val initiatorId: UUID,

    /**
     * 部门负责人初审人 ID
     */
    val firstReviewerId: UUID?,

    /**
     * 部门负责人初审时间
     */
    val firstReviewedAt: LocalDateTime?,

    /**
     * 实际处理人 ID
     */
    val handledBy: UUID?,

    /**
     * 处理时间
     */
    val handledAt: LocalDateTime?,

    /**
     * 驳回原因
     */
    val rejectReason: String?,

    /**
     * 调整记录创建时间
     */
    val createdAt: LocalDateTime?

)
