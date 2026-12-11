package com.eggetteluo.oasystem.user.dto

import java.util.UUID

/**
 * 创建用户请求
 *
 * 角色不由入参指定，服务端统一绑定默认的 EMPLOYEE 角色。
 */
data class CreateUserRequest(
    /**
     * 登录账号，需全局唯一
     */
    val username: String,

    /**
     * 初始密码，入库前做 BCrypt 加密
     */
    val password: String,

    /**
     * 真实姓名
     */
    val realName: String,

    /**
     * 邮箱
     */
    val email: String? = null,

    /**
     * 手机号，非空时需全局唯一
     */
    val phone: String? = null,

    /**
     * 所属部门 ID
     */
    val departmentId: UUID
)
