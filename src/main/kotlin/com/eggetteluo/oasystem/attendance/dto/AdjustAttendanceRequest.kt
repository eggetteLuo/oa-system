package com.eggetteluo.oasystem.attendance.dto

import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentScope
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * HR 手动调整考勤请求
 *
 * 调整范围决定需要提供哪些时间：
 * - CHECK_IN：必须提供 checkInAt，checkOutAt 必须为空
 * - CHECK_OUT：必须提供 checkOutAt，checkInAt 必须为空
 * - BOTH：checkInAt 和 checkOutAt 都必须提供
 *
 * 调整后立即生效，不经过审批流程。
 */
data class AdjustAttendanceRequest(

    /**
     * 被调整的考勤日期，不能晚于今天，且必须是工作日
     */
    @field:NotNull(message = "考勤日期不能为空")
    val attendanceDate: LocalDate,

    /**
     * 本次调整范围
     */
    @field:NotNull(message = "调整范围不能为空")
    val adjustmentScope: AttendanceAdjustmentScope,

    /**
     * 调整后的上班时间，日期部分必须等于 attendanceDate
     */
    val checkInAt: LocalDateTime? = null,

    /**
     * 调整后的下班时间，日期部分必须等于 attendanceDate
     */
    val checkOutAt: LocalDateTime? = null,

    /**
     * 调整原因，必填
     */
    @field:NotBlank(message = "调整原因不能为空")
    @field:Size(max = 500, message = "调整原因不能超过500个字符")
    val reason: String

) {

    /**
     * 验证仅调整上班打卡时的时间参数
     */
    @get:AssertTrue(message = "调整上班打卡时必须提供上班时间，且不能提供下班时间")
    val validCheckInScopeTimes: Boolean
        get() = adjustmentScope != AttendanceAdjustmentScope.CHECK_IN ||
            (checkInAt != null && checkOutAt == null)

    /**
     * 验证仅调整下班打卡时的时间参数
     */
    @get:AssertTrue(message = "调整下班打卡时必须提供下班时间，且不能提供上班时间")
    val validCheckOutScopeTimes: Boolean
        get() = adjustmentScope != AttendanceAdjustmentScope.CHECK_OUT ||
            (checkOutAt != null && checkInAt == null)

    /**
     * 验证同时调整上下班打卡时的时间参数
     */
    @get:AssertTrue(message = "同时调整上下班打卡时必须同时提供上班时间和下班时间")
    val validBothScopeTimes: Boolean
        get() = adjustmentScope != AttendanceAdjustmentScope.BOTH ||
            (checkInAt != null && checkOutAt != null)

    /**
     * 验证下班时间晚于上班时间
     */
    @get:AssertTrue(message = "下班时间必须晚于上班时间")
    val validTimeOrder: Boolean
        get() = checkInAt == null ||
            checkOutAt == null ||
            checkOutAt.isAfter(checkInAt)

    /**
     * 验证上班时间归属的日期
     */
    @get:AssertTrue(message = "上班时间的日期必须与考勤日期一致")
    val validCheckInDate: Boolean
        get() = checkInAt == null ||
            checkInAt.toLocalDate() == attendanceDate

    /**
     * 验证下班时间归属的日期
     */
    @get:AssertTrue(message = "下班时间的日期必须与考勤日期一致")
    val validCheckOutDate: Boolean
        get() = checkOutAt == null ||
            checkOutAt.toLocalDate() == attendanceDate

}
