package com.eggetteluo.oasystem.auth.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component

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

}
