package com.eggetteluo.oasystem.auth.util

import com.eggetteluo.oasystem.auth.config.JwtProperties
import com.eggetteluo.oasystem.auth.dto.JwtPayload
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.stereotype.Component
import java.time.Duration
import java.util.Date
import java.util.UUID
import javax.crypto.SecretKey

/**
 * JWT 工具
 *
 * 只负责 JWT 的签发和解析，登录态是否有效由 TokenService 结合 Redis 判断。
 */
@Component
class JwtUtil(
    jwtProperties: JwtProperties
) {

    /**
     * 签名密钥
     *
     * 由配置项 app.jwt.secret 提供，签名算法为 HMAC-SHA。
     */
    private val secretKey: SecretKey = Keys.hmacShaKeyFor(jwtProperties.secret.toByteArray())

    /**
     * JWT 有效期
     *
     * 由配置项 app.jwt.expiration 提供。
     */
    private val expirationTime: Duration = jwtProperties.expiration

    /**
     * 生成 JWT
     *
     * @param userId 用户 ID，写入 subject
     * @param jti Token 唯一标识，用于和 Redis 中记录的会话比对
     * @return 签名后的 JWT 字符串
     */
    fun generateToken(userId: UUID, jti: String): String {
        val now = System.currentTimeMillis()

        return Jwts.builder()
            .subject(userId.toString())
            .id(jti)
            .issuedAt(Date(now))
            .expiration(Date(now + expirationTime.toMillis()))
            .signWith(secretKey)
            .compact()
    }

    /**
     * 解析 JWT
     *
     * 校验签名和有效期，任一不通过都会抛出 JWT 异常。
     *
     * @param token 待解析的 JWT
     * @return 解析结果，缺少 subject、jti 或过期时间时返回 null
     */
    fun parseToken(token: String): JwtPayload? {
        val claims = Jwts.parser()
            .verifyWith(secretKey)
            .build()
            .parseSignedClaims(token)
            .payload

        val userIdText = claims.subject ?: return null
        val userId = UUID.fromString(userIdText)
        val jti = claims.id ?: return null
        val expiration = claims.expiration ?: return null

        return JwtPayload(
            userId = userId,
            jti = jti,
            expiresAt = expiration.toInstant()
        )
    }

}
