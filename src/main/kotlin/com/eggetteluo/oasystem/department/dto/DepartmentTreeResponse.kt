package com.eggetteluo.oasystem.department.dto

import java.util.UUID

/**
 * 部门树节点
 */
data class DepartmentTreeResponse(
    /**
     * 部门 ID
     */
    val id: UUID,

    /**
     * 部门名称
     */
    val name: String,

    /**
     * 部门描述
     */
    val description: String?,

    /**
     * 父部门 ID，顶级部门为 null
     */
    val parentId: UUID?,

    /**
     * 排序号
     */
    val sortOrder: Int,

    /**
     * 部门负责人 ID
     */
    val leaderId: UUID?,

    /**
     * 子部门，按排序号和名称排好序
     */
    val children: MutableList<DepartmentTreeResponse> = mutableListOf()
)
