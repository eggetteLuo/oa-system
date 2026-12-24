package com.eggetteluo.oasystem.department.dto

import java.util.UUID

/**
 * 部门信息
 */
data class DeptResponse(
    /**
     * 部门 ID
     */
    val id: UUID,

    /**
     * 部门名称
     */
    val name: String,

    /**
     * 部门负责人用户 ID，未设置时为 null
     */
    val leaderId: UUID?,

    /**
     * 父部门 ID，顶级部门为 null
     */
    val parentId: UUID?,

    /**
     * 父部门名称，顶级部门为 null
     */
    val parentName: String?
)
