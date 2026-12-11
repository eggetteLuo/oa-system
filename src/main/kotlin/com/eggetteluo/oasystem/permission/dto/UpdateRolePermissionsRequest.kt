package com.eggetteluo.oasystem.permission.dto

import java.util.UUID

/**
 * 更新角色权限请求
 */
data class UpdateRolePermissionsRequest(
    /**
     * 替换后的完整权限 ID 集合
     *
     * 后端按该集合整体覆盖角色原有权限，传空集合即清空。
     */
    val permissionIds: Set<UUID>
)
