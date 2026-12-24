package com.eggetteluo.oasystem.attendance.enums

/**
 * 考勤调整处理状态
 */
enum class AttendanceAdjustmentStatus {

    /**
     * 待处理或待审批
     */
    PENDING,

    /**
     * 已批准并生效
     */
    APPROVED,

    /**
     * 已驳回
     */
    REJECTED,

    /**
     * 已撤销
     */
    CANCELLED
}