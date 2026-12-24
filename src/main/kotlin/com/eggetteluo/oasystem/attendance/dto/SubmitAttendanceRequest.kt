package com.eggetteluo.oasystem.attendance.dto

import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentScope
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.LocalDate

/**
 * 员工提交补卡申请请求
 *
 * 补卡时间不需要员工填写，系统会按配置的上下班时间自动补对应日期的时间：
 * - CHECK_IN：补系统上班时间
 * - CHECK_OUT：补系统下班时间
 * - BOTH：同时补系统上班时间和下班时间
 *
 * 补卡日期只能是今天之前的工作日；提交后进入待部门负责人初审状态。
 */
data class SubmitAttendanceRequest(

    /**
     * 被调整的考勤日期，必须是过去的工作日
     */
    @field:NotNull(message = "考勤日期不能为空")
    var attendanceDate: LocalDate,

    /**
     * 本次补卡范围
     */
    @field:NotNull(message = "调整范围不能为空")
    var adjustmentScope: AttendanceAdjustmentScope,

    /**
     * 补卡原因，必填
     */
    @field:NotBlank(message = "补卡原因不能为空")
    @field:Size(max = 500, message = "补卡原因不能超过500个字符")
    val reason: String

)
