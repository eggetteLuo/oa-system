package com.eggetteluo.oasystem.auth.controller

import com.eggetteluo.oasystem.auth.dto.LoginRequest
import com.eggetteluo.oasystem.auth.dto.LoginResponse
import com.eggetteluo.oasystem.auth.dto.TokenResponse
import com.eggetteluo.oasystem.auth.service.AuthService
import com.eggetteluo.oasystem.common.response.ApiResponse
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * 认证控制器
 *
 * 提供登录、刷新 Token 和退出登录接口；除登录外都需要携带有效 Token。
 */
@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val authService: AuthService,
) {

    /**
     * 账号密码登录
     *
     * @param request 登录请求，包含账号和密码
     * @return 登录成功后的 Token 与用户基本信息
     */
    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): ApiResponse<LoginResponse> {
        return ApiResponse.success("登录成功", authService.login(request))
    }

    /**
     * 刷新 Token
     *
     * @param authHeader 请求头中的 Authorization，格式为 Bearer xxx
     * @return 新的 Token
     */
    @PostMapping("/refresh")
    fun refreshToken(@RequestHeader("Authorization") authHeader: String): ApiResponse<TokenResponse> {
        return ApiResponse.success("刷新成功", authService.refreshToken(authHeader))
    }

    /**
     * 退出登录
     *
     * @param authHeader 请求头中的 Authorization，格式为 Bearer xxx
     * @return 统一响应对象
     */
    @PostMapping("/logout")
    fun logout(@RequestHeader("Authorization") authHeader: String): ApiResponse<Unit> {
        return ApiResponse.success("退出成功", authService.logout(authHeader))
    }

}