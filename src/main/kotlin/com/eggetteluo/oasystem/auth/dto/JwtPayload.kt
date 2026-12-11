package com.eggetteluo.oasystem.auth.dto

import java.time.Instant
import java.util.UUID

/**
 * JWT 解析结果
 */
data class JwtPayload(
    /**
     * 用户 ID，取自 Token 的 subject
     */
    val userId: UUID,

    /**
     * Token 唯一标识，用于和 Redis 中记录的会话比对
     */
    val jti: String,

    /**
     * 过期时间
     */
    val expiresAt: Instant
)
