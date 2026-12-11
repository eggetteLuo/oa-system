package com.eggetteluo.oasystem.user.repository

import com.eggetteluo.oasystem.user.entity.UserRoleEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

/**
 * 用户角色关联仓储
 *
 * 维护 sys_user_role 中的绑定关系，解除绑定为物理删除。
 */
interface UserRoleRepository : JpaRepository<UserRoleEntity, UUID> {

    /**
     * 查询用户已绑定的全部角色关联
     *
     * 认证时用于加载当前用户的角色。
     *
     * @param userId 用户 ID
     * @return 角色关联列表
     */
    fun findAllByUserId(userId: UUID): List<UserRoleEntity>

    /**
     * 批量查询多个用户的角色关联
     *
     * 列表查询时一次取回全部关联，避免逐个用户查询。
     *
     * @param userIds 用户 ID 集合
     * @return 角色关联列表
     */
    fun findAllByUserIdIn(userIds: Collection<UUID>): List<UserRoleEntity>

    /**
     * 删除用户的全部角色绑定
     *
     * 更新角色时先清空再写入，保证结果与请求一致。
     *
     * @param userId 用户 ID
     */
    fun deleteAllByUserId(userId: UUID)

    /**
     * 删除角色的全部绑定
     *
     * 角色被删除时清理残留关系，避免出现指向空角色的记录。
     *
     * @param roleId 角色 ID
     */
    fun deleteAllByRoleId(roleId: UUID)

    /**
     * 判断用户是否已绑定指定角色
     *
     * @param userId 用户 ID
     * @param roleId 角色 ID
     * @return 已绑定返回 true
     */
    fun existsByUserIdAndRoleId(userId: UUID, roleId: UUID): Boolean

    /**
     * 统计绑定该角色且未被软删除的用户数量
     *
     * 一个用户即使绑定了多个角色，也只统计一次。
     *
     * @param roleId 角色 ID
     * @return 用户数量
     */
    @Query(
        value = """
            select count(distinct ur.userId)
            from UserRoleEntity ur
            where ur.roleId = :roleId
              and exists (
                  select 1 from UserEntity u
                  where u.id = ur.userId and u.deletedAt is null
              )
        """
    )
    fun countDistinctUserByRoleId(@Param("roleId") roleId: UUID): Long

}
