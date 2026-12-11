package com.eggetteluo.oasystem.common.response

/**
 * 接口统一返回格式
 *
 * code 为业务状态码（200 表示成功），message 为提示信息，data 为响应数据，失败时为空。
 */
data class ApiResponse<T>(
    val code: Int,
    val message: String,
    val data: T? = null
) {
    companion object {

        /**
         * 成功响应（默认提示）
         *
         * @param data 响应数据
         * @return 统一响应对象
         */
        fun <T> success(data: T): ApiResponse<T> = ApiResponse(200, "操作成功", data)

        /**
         * 成功响应（自定义提示）
         *
         * @param message 提示信息
         * @param data 响应数据
         * @return 统一响应对象
         */
        fun <T> success(message: String, data: T): ApiResponse<T> = ApiResponse(200, message, data)

        /**
         * 错误响应
         *
         * @param code 业务状态码
         * @param message 错误提示
         * @return 统一响应对象
         */
        fun <T> error(code: Int, message: String): ApiResponse<T> = ApiResponse(code, message, null)
    }
}
