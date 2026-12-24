package com.eggetteluo.oasystem.attendance.dto

import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.format.annotation.DateTimeFormat
import java.time.LocalDate

/**
 * 考勤记录查询条件
 *
 * 所有字段均可选；日期范围传入时必须同时提供开始日期和结束日期。
 */
data class AttendanceHistoryQueryRequest(

    /**
     * 考勤日期下限（含）
     */
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val startDate: LocalDate? = null,

    /**
     * 考勤日期上限（含）
     */
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val endDate: LocalDate? = null,

    /**
     * 当前页码
     */
    @field:Min(value = 0, message = "页码不能小于 0")
    val page: Int = 0,

    /**
     * 每页记录数
     */
    @field:Min(value = 1, message = "每页记录数不能小于 1")
    @field:Max(value = 100, message = "每页记录数不能超过 100")
    val size: Int = 10

) {

    /**
     * 验证日期范围是否成对提供
     */
    @get:AssertTrue(message = "开始日期和结束日期必须同时提供")
    val pairedDateRange: Boolean
        get() = (startDate == null) == (endDate == null)

    /**
     * 验证考勤日期范围
     */
    @get:AssertTrue(message = "开始日期不能晚于结束日期")
    val validDateRange: Boolean
        get() = startDate == null ||
            endDate == null ||
            !startDate.isAfter(endDate)

}
