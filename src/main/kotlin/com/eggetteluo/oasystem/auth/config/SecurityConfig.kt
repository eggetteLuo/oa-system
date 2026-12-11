package com.eggetteluo.oasystem.auth.config

import com.eggetteluo.oasystem.auth.filter.JwtAuthenticationFilter
import com.eggetteluo.oasystem.auth.handler.SecurityExceptionHandler
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter

/**
 * 安全配置
 *
 * 开启方法级权限校验（@PreAuthorize），并声明无状态的过滤器链，
 * 接口权限统一在控制器方法上通过注解控制。
 */
@Configuration
@EnableMethodSecurity
class SecurityConfig(
    private val jwtAuthenticationFilter: JwtAuthenticationFilter,
    private val securityExceptionHandler: SecurityExceptionHandler
) {

    /**
     * 安全过滤器链
     *
     * 关闭 CSRF，只放行登录接口，其余请求都要求认证；
     * 使用无状态会话，并把 JWT 过滤器放在账号密码认证过滤器之前。
     *
     * @param http HttpSecurity 配置对象
     * @return 构建好的过滤器链
     */
    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http.csrf { it.disable() }
            .authorizeHttpRequests { auth ->
                auth.requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll() // 只放行登录接口
                    .anyRequest().authenticated() // 其余全部需要登录
            }
            .sessionManagement { session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS) // 不用 Session
            }
            // 把 JWT 过滤器放在 UsernamePasswordAuthenticationFilter 之前
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter::class.java)
            // 认证错误展示
            .exceptionHandling {
                it.authenticationEntryPoint(securityExceptionHandler)
                it.accessDeniedHandler(securityExceptionHandler)
            }

        return http.build()
    }

}