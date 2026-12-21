package com.eggetteluo.oasystem.attendance.dto

import java.util.UUID

/**
 * 员工月度考勤统计
 */
data class AttendanceMonthlyStatisticsResponse(

    /**
     * 员工 ID
     */
    val userId: UUID,

    /**
     * 年份
     */
    val year: Int,

    /**
     * 月份
     */
    val month: Int,

    /**
     * 有考勤记录的天数
     */
    val recordedDays: Int,

    /**
     * 实际完成上班打卡的天数
     */
    val attendanceDays: Int,

    /**
     * 上下班均正常的天数
     */
    val normalAttendanceDays: Int,

    /**
     * 迟到次数
     */
    val lateDays: Int,

    /**
     * 早退次数
     */
    val earlyLeaveDays: Int,

    /**
     * 上班缺卡次数
     */
    val missingCheckInDays: Int,

    /**
     * 下班缺卡次数
     */
    val missingCheckOutDays: Int,

    /**
     * 累计迟到分钟数
     */
    val totalLateMinutes: Int,

    /**
     * 累计早退分钟数
     */
    val totalEarlyLeaveMinutes: Int

)
