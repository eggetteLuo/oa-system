package com.eggetteluo.oasystem.auth.service

import com.eggetteluo.oasystem.auth.dto.LoginRequest
import com.eggetteluo.oasystem.auth.dto.LoginResponse
import com.eggetteluo.oasystem.auth.dto.TokenResponse
import com.eggetteluo.oasystem.common.exception.BusinessException
import com.eggetteluo.oasystem.user.enums.UserStatus
import com.eggetteluo.oasystem.user.repository.UserRepository
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service

/**
 * 认证服务
 *
 * 负责登录校验、Token 刷新和退出登录，具体的 Token 签发与失效由 TokenService 完成。
 */
@Service
class AuthService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val tokenService: TokenService
) {

    /**
     * 登录
     *
     * 校验账号、密码和用户状态，通过后签发 Token。
     * 账号不存在、密码错误统一返回同一提示，避免暴露账号是否注册。
     *
     * @param request 登录请求
     * @return 登录结果，包含 Token 和用户基本信息
     */
    fun login(request: LoginRequest): LoginResponse {
        // 查用户是否存在（已软删除的用户等同不存在）
        val user = userRepository.findByUsername(request.username)
            ?.takeIf { it.deletedAt == null }
            ?: throw BusinessException(400, "账号或密码错误")

        // 校验密码是否正确
        if (!passwordEncoder.matches(request.password, user.password)) {
            throw BusinessException(400, "账号或密码错误")
        }

        // 校验状态
        if (user.status.name != UserStatus.ACTIVE.name) {
            throw BusinessException(403, "该账号已被禁用或离职")
        }

        // 生成 Token
        val token = tokenService.createToken(user.id!!)

        return LoginResponse(token, user.username, user.realName)
    }

    /**
     * 刷新 Token
     *
     * 剩余有效期充足时直接返回原 Token，进入刷新窗口才会签发新 Token 并替换 Redis 中的 JTI。
     *
     * @param authHeader 请求头中的 Authorization，格式为 Bearer xxx
     * @return 新的 Token
     */
    fun refreshToken(authHeader: String): TokenResponse {
        val oldToken = authHeader.removePrefix("Bearer ").trim()
        // 刷新 Token
        val newToken = tokenService.refreshToken(oldToken) ?: throw BusinessException(401, "登录已失效，请重新登录")
        return TokenResponse(newToken)
    }

    /**
     * 退出登录
     *
     * 删除 Redis 中对应的登录会话，使当前 Token 立即失效。
     *
     * @param authHeader 请求头中的 Authorization，格式为 Bearer xxx
     */
    fun logout(authHeader: String) {
        val token = authHeader.removePrefix("Bearer ").trim()
        // 删除 Token
        val result = tokenService.deleteToken(token)
        if (!result) {
            throw BusinessException(401, "登录已失效，请重新登录")
        }
    }

}
