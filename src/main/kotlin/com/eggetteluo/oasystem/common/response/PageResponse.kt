package com.eggetteluo.oasystem.common.response

import org.springframework.data.domain.Page

/**
 * 通用分页响应
 */
data class PageResponse<T>(

    /**
     * 当前页数据
     */
    val content: List<T>,

    /**
     * 当前页码，从 0 开始
     */
    val page: Int,

    /**
     * 每页记录数
     */
    val size: Int,

    /**
     * 总记录数
     */
    val totalElements: Long,

    /**
     * 总页数
     */
    val totalPages: Int,

    /**
     * 当前页实际记录数
     */
    val numberOfElements: Int

) {

    companion object {

        /**
         * 将 Spring Data 的 Page 转换为通用分页响应
         */
        fun <T : Any> from(page: Page<T>): PageResponse<T> {
            return PageResponse(
                content = page.content,
                page = page.number,
                size = page.size,
                totalElements = page.totalElements,
                totalPages = page.totalPages,
                numberOfElements = page.numberOfElements
            )
        }
    }
}