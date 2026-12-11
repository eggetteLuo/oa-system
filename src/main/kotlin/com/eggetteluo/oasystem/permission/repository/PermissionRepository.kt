package com.eggetteluo.oasystem.permission.repository

import com.eggetteluo.oasystem.permission.entity.PermissionEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

/**
 * 权限数据仓储
 */
interface PermissionRepository : JpaRepository<PermissionEntity, UUID> {

    /**
     * 按权限编码查询
     *
     * @param code 权限编码，如 user:create
     * @return 匹配的权限，不存在时返回 null
     */
    fun findByCode(code: String): PermissionEntity?

    /**
     * 判断权限编码是否已存在
     *
     * @param code 权限编码
     * @return 已存在返回 true
     */
    fun existsByCode(code: String): Boolean

    /**
     * 查询多个角色共同拥有的权限编码
     *
     * 用户绑定多个角色时，用一条语句取回全部权限编码的并集，
     * 避免按角色逐个查询。传入空集合时直接返回空列表。
     *
     * @param roleIds 角色 ID 集合
     * @return 去重后的权限编码，只包含启用且未删除的权限
     */
    @Query(
        value = """
            select distinct p.code
            from PermissionEntity p, RolePermissionEntity rp
            where rp.permissionId = p.id
              and rp.roleId in :roleIds
              and rp.deletedAt is null
              and p.enabled = true
              and p.deletedAt is null
        """
    )
    fun findCodesByRoleIds(@Param("roleIds") roleIds: Collection<UUID>): List<String>

}
