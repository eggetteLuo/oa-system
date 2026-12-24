package com.eggetteluo.oasystem.attendance.enums

/**
 * 考勤调整范围
 */
enum class AttendanceAdjustmentScope {

    /**
     * 调整上班打卡
     */
    CHECK_IN,

    /**
     * 调整下班打卡
     */
    CHECK_OUT,

    /**
     * 同时调整上下班打卡
     */
    BOTH
}