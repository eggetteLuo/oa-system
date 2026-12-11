package com.eggetteluo.oasystem.role.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/**
 * 更新角色请求
 *
 * 角色编码创建后不可修改，这里只允许改名称、描述和启用状态。
 */
data class UpdateRoleRequest(

    /**
     * 角色名称
     */
    @field:NotBlank(message = "角色名称不能为空")
    @field:Size(max = 50, message = "角色名称不能超过50个字符")
    val name: String,

    /**
     * 角色描述
     */
    @field:Size(max = 255, message = "角色描述不能超过255个字符")
    val description: String? = null,

    /**
     * 是否启用
     */
    val enabled: Boolean = true

)
