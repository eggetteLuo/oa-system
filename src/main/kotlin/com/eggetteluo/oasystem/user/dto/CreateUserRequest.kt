package com.eggetteluo.oasystem.user.dto

import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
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
    @field:NotBlank(message = "账号不能为空")
    @field:Size(max = 50, message = "账号不能超过50个字符")
    val username: String,

    /**
     * 初始密码，入库前做 BCrypt 加密
     */
    @field:NotBlank(message = "密码不能为空")
    val password: String,

    /**
     * 真实姓名
     */
    @field:NotBlank(message = "姓名不能为空")
    @field:Size(max = 50, message = "姓名不能超过50个字符")
    val realName: String,

    /**
     * 邮箱
     */
    @field:Email(message = "邮箱格式不正确")
    @field:Size(max = 100, message = "邮箱不能超过100个字符")
    val email: String? = null,

    /**
     * 手机号，非空时需全局唯一
     */
    @field:Size(max = 20, message = "手机号不能超过20个字符")
    val phone: String? = null,

    /**
     * 所属部门 ID
     */
    @field:NotNull(message = "所属部门不能为空")
    val departmentId: UUID,

    /**
     * 角色 ID 列表
     *
     * 传 null 表示使用默认的 EMPLOYEE 角色；
     * 传空列表视为参数错误。
     */
    val roleIds: List<UUID>? = null
) {

    /**
     * 验证角色列表：传了就至少选一个
     */
    @get:AssertTrue(message = "请至少选择一个角色")
    val validRoleIds: Boolean
        get() = roleIds == null || roleIds.isNotEmpty()

}
