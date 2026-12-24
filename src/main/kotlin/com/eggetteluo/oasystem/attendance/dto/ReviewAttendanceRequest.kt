package com.eggetteluo.oasystem.attendance.dto

import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Size

/**
 * 补卡申请审批请求
 *
 * 部门负责人初审与 HR 终审共用；驳回时必须填写驳回原因。
 */
data class ReviewAttendanceRequest(

    /**
     * 是否通过审批
     */
    val approved: Boolean,

    /**
     * 驳回原因，驳回时必填
     */
    @field:Size(max = 500, message = "驳回原因不能超过500个字符")
    val rejectReason: String? = null

) {

    /**
     * 驳回时必须填写驳回原因
     */
    @get:AssertTrue(message = "驳回申请时必须填写驳回原因")
    val validRejectReason: Boolean
        get() = approved || !rejectReason.isNullOrBlank()

}
