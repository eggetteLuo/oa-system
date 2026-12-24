package com.eggetteluo.oasystem.user.dto

import com.eggetteluo.oasystem.user.enums.UserStatus
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.util.UUID

/**
 * 更新用户请求
 *
 * 所有字段传 null 表示不修改；
 * email / phone 传空字符串表示清空。
 */
data class UpdateUserRequest(

    /**
     * 真实姓名，必填
     */
    @field:NotBlank(message = "姓名不能为空")
    @field:Size(max = 50, message = "姓名不能超过50个字符")
    val realName: String,

    /**
     * 邮箱
     *
     * 传 null 不修改，传空字符串清空。
     */
    @field:Email(message = "邮箱格式不正确")
    @field:Size(max = 100, message = "邮箱不能超过100个字符")
    val email: String? = null,

    /**
     * 手机号
     *
     * 传 null 不修改，传空字符串清空；非空时需保证全局唯一。
     */
    @field:Size(max = 20, message = "手机号不能超过20个字符")
    val phone: String? = null,

    /**
     * 部门 ID，传 null 不修改
     */
    val departmentId: UUID? = null,

    /**
     * 角色 ID 列表
     *
     * 传 null 不修改，传入时整体替换为该组角色；
     * 空列表会被拒绝，用户至少要保留一个角色。
     */
    val roleIds: List<UUID>? = null,

    /**
     * 用户状态，传 null 不修改
     */
    val status: UserStatus? = null

) {

    /**
     * 验证角色列表：传了就至少保留一个角色
     */
    @get:AssertTrue(message = "请至少选择一个角色")
    val validRoleIds: Boolean
        get() = roleIds == null || roleIds.isNotEmpty()

}
