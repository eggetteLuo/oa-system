package com.eggetteluo.oasystem.attendance.dto

import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentScope
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentSource
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentStatus
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.format.annotation.DateTimeFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

/**
 * 考勤调整记录查询条件
 *
 * 所有筛选条件均为可选，为空表示不限制该条件。
 */
data class AttendanceAdjustmentQueryRequest(

    /**
     * 被调整考勤的员工 ID
     */
    val userId: UUID? = null,

    /**
     * 处理人 ID
     */
    val handledBy: UUID? = null,

    /**
     * 调整范围
     */
    val adjustmentScope: AttendanceAdjustmentScope? = null,

    /**
     * 调整来源
     */
    val source: AttendanceAdjustmentSource? = null,

    /**
     * 处理状态
     */
    val status: AttendanceAdjustmentStatus? = null,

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
     * 记录创建时间下限（含）
     */
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    val createdAtStart: LocalDateTime? = null,

    /**
     * 记录创建时间上限（含）
     */
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    val createdAtEnd: LocalDateTime? = null,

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
     * 验证考勤日期范围
     */
    @get:AssertTrue(message = "开始日期不能晚于结束日期")
    val validDateRange: Boolean
        get() = startDate == null ||
            endDate == null ||
            !startDate.isAfter(endDate)

    /**
     * 验证创建时间范围
     */
    @get:AssertTrue(message = "创建开始时间不能晚于结束时间")
    val validCreatedAtRange: Boolean
        get() = createdAtStart == null ||
            createdAtEnd == null ||
            !createdAtStart.isAfter(createdAtEnd)

}
