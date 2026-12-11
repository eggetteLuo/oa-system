package com.eggetteluo.oasystem.user.dto

import java.util.UUID

/**
 * 用户角色摘要
 *
 * 只返回展示需要的最少字段，避免把角色实体整个暴露出去。
 */
data class UserRoleSummary(

    /**
     * 角色 ID
     */
    val id: UUID,

    /**
     * 角色编码，如 ADMIN、HR
     */
    val code: String,

    /**
     * 角色名称
     */
    val name: String

)
