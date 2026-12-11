package com.eggetteluo.oasystem.department.dto

import jakarta.validation.constraints.NotBlank
import java.util.UUID

/**
 * 创建部门请求
 */
data class CreateDeptRequest(
    /**
     * 部门名称
     */
    @field:NotBlank
    val name: String,

    /**
     * 部门描述
     */
    val description: String = "",

    /**
     * 父部门 ID
     *
     * 传入后建立为该部门的子部门，形成树状结构；为空表示顶级部门。
     */
    val parentId: UUID? = null,

    /**
     * 排序号，默认按 0 处理
     */
    val sortOrder: Int? = null
)
