package com.eggetteluo.oasystem.permission.repository

import com.eggetteluo.oasystem.permission.entity.RolePermissionEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.*

/**
 * 角色权限关联仓储
 */
interface RolePermissionRepository : JpaRepository<RolePermissionEntity, UUID> {

    /**
     * 查询角色已分配的权限关联
     *
     * @param roleId 角色 ID
     * @return 角色权限关联列表
     */
    fun findAllByRoleId(roleId: UUID): List<RolePermissionEntity>

    /**
     * 删除角色下的全部权限关联
     *
     * 重新分配角色权限前先整体清空。
     *
     * @param roleId 角色 ID
     */
    fun deleteAllByRoleId(roleId: UUID)

    /**
     * 判断角色是否已拥有指定权限
     *
     * @param roleId 角色 ID
     * @param permissionId 权限 ID
     * @return 已拥有返回 true
     */
    fun existsByRoleIdAndPermissionId(
        roleId: UUID,
        permissionId: UUID
    ): Boolean

}
