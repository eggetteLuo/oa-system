package com.eggetteluo.oasystem.role.dto

import java.time.LocalDateTime
import java.util.UUID

/**
 * 角色信息
 */
data class RoleResponse(
    /**
     * 角色 ID
     */
    val id: UUID,

    /**
     * 角色编码
     */
    val code: String,

    /**
     * 角色名称
     */
    val name: String,

    /**
     * 角色描述
     */
    val description: String?,

    /**
     * 是否启用
     */
    val enabled: Boolean,

    /**
     * 是否为系统内置角色
     */
    val builtIn: Boolean,

    /**
     * 该角色下的用户数，已软删除的用户不计入
     */
    val userCount: Long,

    /**
     * 创建时间
     */
    val createdAt: LocalDateTime?
)
