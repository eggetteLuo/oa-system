package com.eggetteluo.oasystem.auth.handler

import com.eggetteluo.oasystem.common.response.ApiResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.access.AccessDeniedHandler
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

/**
 * 安全异常处理器
 *
 * 同时实现 AuthenticationEntryPoint 和 AccessDeniedHandler，
 * 把过滤器链中的认证、鉴权失败也转换成统一响应格式，避免返回默认错误页。
 */
@Component
class SecurityExceptionHandler(
    private val objectMapper: ObjectMapper
) : AuthenticationEntryPoint, AccessDeniedHandler {

    /**
     * 未认证处理
     *
     * 请求未携带有效 Token 或登录态已失效时返回 401。
     *
     * @param request 当前请求
     * @param response 当前响应
     * @param authException 认证异常
     */
    override fun commence(
        request: HttpServletRequest,
        response: HttpServletResponse,
        authException: AuthenticationException
    ) {
        writeResponse(response, 401, "登录状态已失效，请重新登录")
    }

    /**
     * 权限不足处理
     *
     * 已认证但缺少访问该资源所需的权限时返回 403。
     *
     * @param request 当前请求
     * @param response 当前响应
     * @param accessDeniedException 权限异常
     */
    override fun handle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        accessDeniedException: AccessDeniedException
    ) {
        writeResponse(response, 403, "没有权限访问该资源")
    }

    /**
     * 输出统一格式的错误响应
     *
     * @param response 当前响应
     * @param code 业务状态码
     * @param message 错误提示
     */
    private fun writeResponse(
        response: HttpServletResponse,
        code: Int,
        message: String
    ) {
        if (response.isCommitted) return

        response.status = code
        response.characterEncoding = "UTF-8"
        response.contentType = "application/json;charset=UTF-8"

        objectMapper.writeValue(
            response.outputStream,
            ApiResponse.error<Unit>(code, message)
        )
    }
}