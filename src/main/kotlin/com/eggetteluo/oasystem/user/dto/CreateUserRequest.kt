package com.eggetteluo.oasystem.user.dto

import java.util.UUID

/**
 * 创建用户请求
 *
 * 不传 roleIds 时服务端统一绑定默认的 EMPLOYEE 角色；
 * 传入时按提交的角色绑定，可以是多个。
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
    val departmentId: UUID,

    /**
     * 角色 ID 列表
     *
     * 传 null 表示使用默认的 EMPLOYEE 角色；
     * 传空列表视为参数错误。
     */
    val roleIds: List<UUID>? = null
)
