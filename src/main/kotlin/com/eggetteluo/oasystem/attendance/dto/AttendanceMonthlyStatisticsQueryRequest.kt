package com.eggetteluo.oasystem.attendance.dto

import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min

/**
 * 月度考勤统计查询条件
 */
data class AttendanceMonthlyStatisticsQueryRequest(

    /**
     * 统计年份
     */
    @field:Min(value = 1, message = "年份不合法")
    @field:Max(value = 9999, message = "年份不合法")
    val year: Int = 0,

    /**
     * 统计月份
     */
    @field:Min(value = 1, message = "月份必须在 1 到 12 之间")
    @field:Max(value = 12, message = "月份必须在 1 到 12 之间")
    val month: Int = 0

)
