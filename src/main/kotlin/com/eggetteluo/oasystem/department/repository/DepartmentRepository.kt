package com.eggetteluo.oasystem.department.repository

import com.eggetteluo.oasystem.department.entity.DepartmentEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

/**
 * 部门数据仓储
 */
interface DepartmentRepository : JpaRepository<DepartmentEntity, UUID> {

    /**
     * 按部门名称查询
     *
     * @param name 部门名称
     * @return 匹配的部门，不存在时返回 null
     */
    fun findByName(name: String): DepartmentEntity?

    /**
     * 查询全部部门，按排序号升序、名称升序排列
     *
     * @return 部门列表
     */
    fun findAllByOrderBySortOrderAscNameAsc(): List<DepartmentEntity>

    /**
     * 查询指定父部门下的直属子部门
     *
     * @param parentId 父部门 ID，传 null 时查询顶级部门
     * @return 子部门列表
     */
    fun findAllByParentId(parentId: UUID?): List<DepartmentEntity>

    /**
     * 判断指定部门下是否存在子部门
     *
     * 常用于删除部门前的校验。
     *
     * @param parentId 父部门 ID
     * @return 存在子部门返回 true
     */
    fun existsByParentId(parentId: UUID): Boolean

    /**
     * 判断同一父部门下是否已存在同名部门
     *
     * @param name 部门名称
     * @param parentId 父部门 ID，顶级部门传 null
     * @return 已存在返回 true
     */
    fun existsByNameAndParentId(name: String, parentId: UUID?): Boolean

}
