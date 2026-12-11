package com.eggetteluo.oasystem.user.entity

import com.eggetteluo.oasystem.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.util.UUID

/**
 * 用户角色关联实体
 *
 * 对应 sys_user_role 表，(user_id, role_id) 唯一，一个用户可以绑定多个角色，
 * 认证时把这些角色的权限取并集。
 *
 * 解除绑定时使用物理删除而非软删除：软删除的记录仍占用唯一约束，
 * 会导致同一角色无法再次绑定给该用户。
 */
@Entity
@Table(
    name = "sys_user_role",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_sys_user_role",
            columnNames = ["user_id", "role_id"]
        )
    ]
)
class UserRoleEntity(

    /**
     * 用户 ID
     */
    @Column(
        name = "user_id",
        nullable = false,
        updatable = false
    )
    var userId: UUID = UUID(0, 0),

    /**
     * 角色 ID
     */
    @Column(
        name = "role_id",
        nullable = false,
        updatable = false
    )
    var roleId: UUID = UUID(0, 0)

) : BaseEntity()
