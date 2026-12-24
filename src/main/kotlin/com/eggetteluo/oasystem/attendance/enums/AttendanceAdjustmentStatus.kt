package com.eggetteluo.oasystem.attendance.enums

/**
 * 考勤调整处理状态
 */
enum class AttendanceAdjustmentStatus {

    /**
     * 待处理或待部门负责人初审
     */
    PENDING,

    /**
     * 部门负责人初审已通过，待 HR 终审
     */
    PENDING_HR,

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