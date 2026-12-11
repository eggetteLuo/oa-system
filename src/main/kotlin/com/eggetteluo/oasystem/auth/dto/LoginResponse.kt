package com.eggetteluo.oasystem.auth.dto

/**
 * 登录结果
 */
data class LoginResponse(
    /**
     * 签发成功的 JWT
     */
    val token: String,

    /**
     * 登录账号
     */
    val username: String,

    /**
     * 真实姓名
     */
    val realName: String
)
