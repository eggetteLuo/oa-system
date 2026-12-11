package com.eggetteluo.oasystem.auth.dto

/**
 * Token 响应
 */
data class TokenResponse(
    /**
     * 刷新后的 JWT
     */
    val token: String,

    /**
     * Token 类型，用于拼接 Authorization 头
     */
    val tokenType: String = "Bearer",
)
