package com.eggetteluo.oasystem.common.exception

/**
 * 自定义业务异常
 *
 * 业务校验失败时抛出，由 GlobalExceptionHandler 捕获后按 code 和 message 直接返回，
 * 因此 code 既是响应体中的业务码，也是前端的判断依据。
 *
 * @param code 业务状态码，默认 400
 * @param message 错误提示，会原样返回给前端
 */
class BusinessException(
    val code: Int = 400,
    override val message: String
) : RuntimeException(message)
