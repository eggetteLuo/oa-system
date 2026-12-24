package com.eggetteluo.oasystem.auth.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component
import java.time.Duration

/**
 * JWT 配置
 *
 * 对应 application.yaml 中的 app.jwt 配置项。
 */
@Component
@ConfigurationProperties(prefix = "app.jwt")
class JwtProperties {

    /**
     * JWT 签名密钥
     *
     * 用于 HS256 签名，UTF-8 编码后至少需要 32 字节；
     * 生产环境应通过环境变量 JWT_SECRET 覆盖，不要提交真实密钥。
     */
    var secret: String = ""

    /**
     * Token 有效期
     *
     * 同时决定 JWT 的过期时间和 Redis 登录会话的存活时间。
     */
    var expiration: Duration = Duration.ofHours(24)

    /**
     * Redis 登录会话 Key 的前缀
     *
     * 完整 Key 为 `${keyPrefix}{userId}`，值为该会话的 JTI。
     */
    var keyPrefix: String = "login:session:"

    /**
     * 刷新阈值
     *
     * 剩余有效期低于该值时，刷新接口才会签发新 Token。
     */
    var refreshThreshold: Duration = Duration.ofHours(6)

}
