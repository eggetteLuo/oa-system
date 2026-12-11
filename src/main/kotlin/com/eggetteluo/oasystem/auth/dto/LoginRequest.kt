package com.eggetteluo.oasystem.auth.dto

import jakarta.validation.constraints.NotBlank

/**
 * 登录请求
 */
data class LoginRequest(

    /**
     * 登录账号
     */
    @field:NotBlank(message = "用户名不能为空")
    val username: String,

    /**
     * 登录密码
     *
     * 明文传输，服务端与库中的 BCrypt 密文比对。
     */
    @field:NotBlank(message = "密码不能为空")
    val password: String
)
