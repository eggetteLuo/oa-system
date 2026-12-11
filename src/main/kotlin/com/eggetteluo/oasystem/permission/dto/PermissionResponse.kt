package com.eggetteluo.oasystem.permission.dto

import java.util.UUID

/**
 * 权限信息
 */
data class PermissionResponse(
    /**
     * 权限 ID
     */
    val id: UUID,

    /**
     * 权限编码
     */
    val code: String,

    /**
     * 权限名称
     */
    val name: String,

    /**
     * 权限描述
     */
    val description: String?,

    /**
     * 是否启用
     */
    val enabled: Boolean,

    /**
     * 是否为系统内置权限
     */
    val builtIn: Boolean
)
