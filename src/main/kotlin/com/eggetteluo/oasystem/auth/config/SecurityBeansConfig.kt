package com.eggetteluo.oasystem.auth.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder

/**
 * 安全加密处理（BCrypt）
 */
@Configuration
class SecurityBeansConfig {

    /**
     * 密码编码器
     *
     * 使用 BCrypt 对用户密码进行加密和校验。
     *
     * @return BCrypt 密码编码器
     */
    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

}