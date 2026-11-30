package com.eggetteluo.oasystem.user.entity

import com.eggetteluo.oasystem.common.entity.BaseEntity
import com.eggetteluo.oasystem.user.enums.UserStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import java.util.UUID

@Entity
@Table(name = "sys_user")
class UserEntity(

    /**
     * 工号
     */
    @Column(nullable = false, unique = true, length = 20, updatable = false)
    var employeeNo: String = "",

    /**
     * 用户账号
     */
    @Column(nullable = false, unique = true, length = 50)
    var username: String = "",

    /**
     * 密码
     */
    @Column(nullable = false)
    var password: String = "",

    /**
     * 真实姓名
     */
    @Column(nullable = false, length = 50)
    var realName: String = "",

    /**
     * 邮箱
     */
    @Column(length = 100)
    var email: String? = null,

    /**
     * 手机号
     */
    @Column(length = 20, unique = true)
    var phone: String? = null,

    /**
     * 用户状态
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var status: UserStatus = UserStatus.ACTIVE,

    /**
     * 角色 ID
     */
    @Column(name = "role_id", nullable = false)
    var roleId: UUID,

    /**
     * 所属部门 ID
     */
    @Column(name = "department_id", nullable = false)
    var departmentId: UUID

) : BaseEntity()
