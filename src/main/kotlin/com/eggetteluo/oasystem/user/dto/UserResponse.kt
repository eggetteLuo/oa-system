package com.eggetteluo.oasystem.user.dto

import com.eggetteluo.oasystem.user.enums.UserStatus
import java.time.LocalDateTime
import java.util.UUID

/**
 * 用户信息
 */
data class UserResponse(
    /**
     * 用户 ID
     */
    val id: UUID,

    /**
     * 工号
     */
    val employeeNo: String,

    /**
     * 登录账号
     */
    val username: String,

    /**
     * 真实姓名
     */
    val realName: String,

    /**
     * 邮箱
     */
    val email: String? = null,

    /**
     * 手机号
     */
    val phone: String? = null,

    /**
     * 用户状态
     */
    val status: UserStatus,

    /**
     * 已绑定的角色，按编码升序排列
     */
    val roles: List<UserRoleSummary> = emptyList(),

    /**
     * 所属部门名称
     */
    val departmentName: String?,

    /**
     * 创建时间
     */
    val createdAt: LocalDateTime?
)
