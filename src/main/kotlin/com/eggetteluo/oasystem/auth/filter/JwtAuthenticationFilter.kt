package com.eggetteluo.oasystem.auth.filter

import com.eggetteluo.oasystem.auth.principal.LoginUserPrincipal
import com.eggetteluo.oasystem.auth.service.TokenService
import com.eggetteluo.oasystem.permission.repository.PermissionRepository
import com.eggetteluo.oasystem.role.repository.RoleRepository
import com.eggetteluo.oasystem.user.enums.UserStatus
import com.eggetteluo.oasystem.user.repository.UserRepository
import com.eggetteluo.oasystem.user.repository.UserRoleRepository
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.data.repository.findByIdOrNull
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.core.userdetails.User
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

/**
 * JWT 认证过滤器
 *
 * 每个请求进入时尝试从 Authorization 头解析 Token，
 * 校验通过就把用户、其全部角色和角色权限的并集组装成认证对象写入 SecurityContext，
 * 校验不通过则保持匿名，由后续的鉴权逻辑决定是否放行。
 */
@Component
class JwtAuthenticationFilter(
    private val userRepository: UserRepository,
    private val userRoleRepository: UserRoleRepository,
    private val roleRepository: RoleRepository,
    private val permissionRepository: PermissionRepository,
    private val tokenService: TokenService
) : OncePerRequestFilter() {

    /**
     * 解析 JWT 并建立登录态
     *
     * 依次校验 Token 签名、有效期、Redis 中的 JTI、用户状态和角色状态，
     * 全部通过后把用户全部角色的权限并集写入安全上下文；任一环节不通过都不会建立认证。
     *
     * @param request 当前请求
     * @param response 当前响应
     * @param filterChain 过滤器链
     */
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        // 已经认证过则不重复处理
        if (SecurityContextHolder.getContext().authentication != null) {
            filterChain.doFilter(request, response)
            return
        }

        // 获取请求头
        val authHeader = request.getHeader("Authorization")
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response)
            return
        }

        // 获取 Token
        val token = authHeader.substring(7).trim()
        if (token.isEmpty()) {
            filterChain.doFilter(request, response)
            return
        }

        // 校验 JWT 和 Redis 中的 JTI
        val userId = tokenService.getUserIdByToken(token)
        if (userId == null) {
            filterChain.doFilter(request, response)
            return
        }

        // 查询用户信息
        val userEntity = userRepository.findByIdOrNull(userId)

        // 用户不存在或已被软删除，清除登录状态
        if (userEntity == null || userEntity.deletedAt != null) {
            tokenService.deleteToken(token)
            filterChain.doFilter(request, response)
            return
        }

        // 检查用户状态，用户被禁用或离职也清除登录状态
        if (userEntity.status != UserStatus.ACTIVE) {
            tokenService.deleteToken(token)
            filterChain.doFilter(request, response)
            return
        }

        // 查询用户的全部角色绑定
        val bindings = userRoleRepository.findAllByUserId(userId)
        val roleIds = bindings.map { it.roleId }.distinct()

        // 一次取回角色详情，过滤掉不存在、已删除和被禁用的角色
        val roles = if (roleIds.isEmpty()) {
            emptyList()
        } else {
            roleRepository.findAllById(roleIds)
                .filter { it.deletedAt == null && it.enabled }
        }

        // 没有任何可用角色，不建立认证
        if (roles.isEmpty()) {
            filterChain.doFilter(request, response)
            return
        }

        // 构建 Spring Security 权限合集
        val authorities = mutableSetOf<SimpleGrantedAuthority>()

        // 每个角色对应一个 ROLE_ 前缀权限
        roles.forEach { role ->
            authorities.add(SimpleGrantedAuthority("ROLE_${role.code}"))
        }

        // 全部角色的业务权限取并集
        val permissionCodes = permissionRepository.findCodesByRoleIds(
            roles.mapNotNull { it.id }
        )
        permissionCodes.forEach { code ->
            authorities.add(SimpleGrantedAuthority(code))
        }

        // 创建自定义认证主体，包含用户 ID 和用户名
        val principal = LoginUserPrincipal(
            userId = userId,
            username = userEntity.username
        )

        // 创建认证对象
        val authentication = UsernamePasswordAuthenticationToken(
            principal,
            null,
            authorities
        )

        authentication.details = WebAuthenticationDetailsSource().buildDetails(request)

        // 设置 Spring Security 上下文
        val context = SecurityContextHolder.createEmptyContext()
        context.authentication = authentication

        SecurityContextHolder.setContext(context)

        // 继续执行过滤器链
        filterChain.doFilter(request, response)
    }
}
