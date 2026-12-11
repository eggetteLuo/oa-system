package com.eggetteluo.oasystem.user.dto

import jakarta.validation.constraints.NotEmpty
import java.util.UUID

/**
 * 更新用户角色请求
 *
 * 整体替换语义：提交的角色集合即为用户最终绑定的全部角色。
 * 至少要保留一个角色，避免用户登录后没有任何可用权限。
 */
data class UpdateUserRolesRequest(

    /**
     * 角色 ID 列表，不能为空
     */
    @field:NotEmpty(message = "请至少选择一个角色")
    val roleIds: List<UUID>

)
