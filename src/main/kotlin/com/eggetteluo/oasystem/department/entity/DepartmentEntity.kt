package com.eggetteluo.oasystem.department.entity

import com.eggetteluo.oasystem.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.util.UUID

/**
 * 部门实体
 *
 * 对应 sys_department 表，通过 parentId 自关联组成部门树。
 */
@Entity
@Table(name = "sys_department")
class DepartmentEntity(

    /**
     * 部门名称
     *
     * 同一父部门下不允许重名。
     */
    @Column(nullable = false, length = 100)
    var name: String = "",

    /**
     * 部门描述
     */
    @Column(length = 255)
    var description: String? = null,

    /**
     * 排序号
     *
     * 同级部门按该值升序展示，值相同时再按名称排序。
     */
    @Column(nullable = false)
    var sortOrder: Int = 0,

    /**
     * 部门负责人 ID
     *
     * 只记录用户 ID，不建立外键关联。
     */
    @Column
    var leaderId: UUID? = null,

    /**
     * 是否启用
     */
    @Column(nullable = false)
    var enabled: Boolean = true,

    /**
     * 父部门 ID
     *
     * 为 null 表示顶级部门。
     */
    @Column
    var parentId: UUID? = null

) : BaseEntity()
