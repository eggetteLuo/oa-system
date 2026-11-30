package com.eggetteluo.oasystem.department.repository

import com.eggetteluo.oasystem.department.entity.DepartmentEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface DepartmentRepository : JpaRepository<DepartmentEntity, UUID> {

    fun findByName(name: String): DepartmentEntity?

    fun findAllByOrderBySortOrderAscNameAsc(): List<DepartmentEntity>

    fun findAllByParentId(parentId: UUID?): List<DepartmentEntity>

    fun existsByParentId(parentId: UUID): Boolean

    fun existsByNameAndParentId(name: String, parentId: UUID?): Boolean

    /**
     * 查询用户负责的部门及所有下级部门 ID
     */
    @Query(
        value = """
        WITH RECURSIVE managed_departments(id) AS (

            -- 第一步：查询当前用户直接负责的部门
            SELECT d.id
            FROM sys_department d
            WHERE d.leader_id = :userId
              AND d.deleted_at IS NULL

            UNION

            -- 第二步：递归查询所有下级部门
            SELECT child.id
            FROM sys_department child
            INNER JOIN managed_departments parent
                ON child.parent_id = parent.id
            WHERE child.deleted_at IS NULL
        )

        SELECT id
        FROM managed_departments
    """,
        nativeQuery = true
    )
    fun findManagedDepartmentIds(
        @Param("userId") userId: UUID
    ): List<UUID>

}