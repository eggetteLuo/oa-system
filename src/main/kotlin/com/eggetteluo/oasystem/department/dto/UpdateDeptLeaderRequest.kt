package com.eggetteluo.oasystem.department.dto

import java.util.UUID

/**
 * 修改部门负责人请求
 *
 * leaderId 传 null 或省略表示解除该部门负责人。
 */
data class UpdateDeptLeaderRequest(

    /**
     * 新负责人用户 ID，为 null 表示清除负责人
     */
    val leaderId: UUID? = null

)
