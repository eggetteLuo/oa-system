package com.eggetteluo.oasystem.common.exception

import com.eggetteluo.oasystem.common.response.ApiResponse
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.authorization.AuthorizationDeniedException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.servlet.NoHandlerFoundException
import org.springframework.web.servlet.resource.NoResourceFoundException
import tools.jackson.databind.DatabindException

/**
 * 全局异常处理器
 *
 * 把各类异常统一转换成本项目的 ApiResponse 结构，
 * 保证无论成功还是失败，前端拿到的响应格式都一致。
 */
@RestControllerAdvice
class GlobalExceptionHandler {

    /**
     * 处理业务异常
     *
     * 直接使用异常中携带的业务码和提示返回。
     *
     * @param e 业务异常
     * @return 统一错误响应
     */
    @ExceptionHandler(BusinessException::class)
    fun handleBusinessException(e: BusinessException): ApiResponse<Unit> {
        return ApiResponse.error(e.code, e.message)
    }

    /**
     * 处理数据库约束冲突
     *
     * 例如插入重复的用户名、工号或手机号。
     *
     * @param e 数据完整性异常
     * @return 统一错误响应
     */
    @ExceptionHandler(DataIntegrityViolationException::class)
    fun handleDataIntegrityException(e: DataIntegrityViolationException): ApiResponse<Unit> {
        e.printStackTrace() // 打印堆栈便于排查具体冲突字段
        return ApiResponse.error(400, "数据已存在或不符合规范，请检查唯一字段")
    }

    /**
     * 处理请求体解析异常
     *
     * 尽量从解析异常中提取缺失的字段名，返回更明确的提示。
     *
     * @param e 请求体不可读异常
     * @return 统一错误响应
     */
    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleMessageNotReadable(e: HttpMessageNotReadableException): ApiResponse<Unit> {
        val cause = e.cause
        if (cause is DatabindException) {
            val path = cause.path
            if (path.isNotEmpty()) {
                val fieldName = path[0].propertyName
                if (fieldName != null) {
                    return ApiResponse.error(400, "缺少必要的参数: '$fieldName'")
                }
            }
        }
        // 如果无法提取具体字段，返回通用提示
        return ApiResponse.error(400, "请求体格式错误或缺少必要的参数")
    }

    /**
     * 处理参数校验失败
     *
     * 取第一条字段校验错误的信息返回。
     *
     * @param e 参数校验异常
     * @return 统一错误响应
     */
    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidationException(e: MethodArgumentNotValidException): ApiResponse<Unit> {
        val errorMessage = e.bindingResult.fieldErrors.firstOrNull()?.defaultMessage ?: "参数校验失败"
        return ApiResponse.error(400, errorMessage)
    }

    /**
     * 处理请求方法不支持异常
     *
     * 例如用 GET 调用了只支持 POST 的接口。
     *
     * @param e 请求方法不支持异常
     * @return 统一错误响应
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
    fun handleMethodNotSupportedException(
        e: HttpRequestMethodNotSupportedException
    ): ApiResponse<Unit> {
        return ApiResponse.error(405, "当前接口不支持 ${e.method} 请求，请检查请求方式")
    }

    /**
     * 处理 Spring Security 方法级权限校验失败
     *
     * @PreAuthorize 不通过时由 Spring Security 6 抛出该异常。
     *
     * @param e 授权拒绝异常
     * @return 统一错误响应
     */
    @ExceptionHandler(AuthorizationDeniedException::class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    fun handleAuthorizationDeniedException(
        e: AuthorizationDeniedException
    ): ApiResponse<Unit> {
        e.printStackTrace()
        return ApiResponse.error(403, "权限不足，无权访问该资源")
    }

    /**
     * 处理其他 Spring Security 权限不足异常
     *
     * 兼容非方法级校验场景抛出的 AccessDeniedException。
     *
     * @param e 权限不足异常
     * @return 统一错误响应
     */
    @ExceptionHandler(AccessDeniedException::class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    fun handleAccessDeniedException(
        e: AccessDeniedException
    ): ApiResponse<Unit> {
        e.printStackTrace()
        return ApiResponse.error(403, "权限不足，无权访问该资源")
    }

    /**
     * 处理接口不存在异常
     *
     * @param e 未找到处理器异常
     * @return 统一错误响应
     */
    @ExceptionHandler(NoHandlerFoundException::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun handleNoHandlerFoundException(
        e: NoHandlerFoundException
    ): ApiResponse<Unit> {
        e.printStackTrace()
        return ApiResponse.error(404, "请求的接口不存在")
    }

    /**
     * 处理静态资源不存在异常
     *
     * 路径未匹配到任何接口时，Spring 会把它当成静态资源处理并抛出该异常。
     *
     * @param e 资源未找到异常
     * @return 统一错误响应
     */
    @ExceptionHandler(NoResourceFoundException::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun handleNoResourceFoundException(
        e: NoResourceFoundException
    ): ApiResponse<Unit> {
        e.printStackTrace()
        return ApiResponse.error(404, "请求的接口或资源不存在")
    }

    /**
     * 兜底异常处理
     *
     * 未在上面明确列出的异常都走这里，对外只返回通用提示，详细堆栈打到控制台。
     *
     * @param e 未预期的异常
     * @return 统一错误响应
     */
    @ExceptionHandler(Exception::class)
    fun handleException(e: Exception): ApiResponse<Unit> {
        e.printStackTrace()
        return ApiResponse.error(500, "系统内部错误，请联系管理员")
    }

}