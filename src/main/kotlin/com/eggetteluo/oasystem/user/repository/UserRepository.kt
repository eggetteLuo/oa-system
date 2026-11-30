package com.eggetteluo.oasystem.user.repository

import com.eggetteluo.oasystem.user.entity.UserEntity
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface UserRepository : JpaRepository<UserEntity, UUID> {

    // 登录时需要用账号查用户
    fun findByUsername(username: String): UserEntity?

    // 手机号唯一，更新时用于校验重复
    fun findByPhone(phone: String): UserEntity?

    @EntityGraph(attributePaths = ["department"])
    override fun findAll(): List<UserEntity>

    fun existsByUsername(username: String): Boolean

    // 统计角色下未删除的用户，软删除的用户不占用角色
    fun countByRoleIdAndDeletedAtIsNull(roleId: UUID): Long

    /**
     * 查询指定部门下的所有用户
     */
    fun findAllByDepartmentIdIn(departmentIds: Collection<UUID>): List<UserEntity>

}