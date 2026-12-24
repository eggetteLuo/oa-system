package com.eggetteluo.oasystem.attendance.enums

/**
 * 考勤调整来源
 */
enum class AttendanceAdjustmentSource {

    /**
     * HR 或管理员直接手动调整
     */
    HR_MANUAL,

    /**
     * 员工主动提交补卡申请
     */
    EMPLOYEE_REQUEST
}