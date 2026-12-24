package com.eggetteluo.oasystem.department.repository

import com.eggetteluo.oasystem.department.entity.DepartmentEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

/**
 * 部门数据仓储
 */
interface DepartmentRepository : JpaRepository<DepartmentEntity, UUID> {

    /**
     * 查询全部部门，按排序号升序、名称升序排列
     *
     * @return 部门列表
     */
    fun findAllByOrderBySortOrderAscNameAsc(): List<DepartmentEntity>

    /**
     * 查询指定负责人负责的全部部门
     *
     * 用于补卡初审时按部门负责人数据关系确定待审批范围。
     *
     * @param leaderId 部门负责人用户 ID
     * @return 该负责人负责的部门列表
     */
    fun findAllByLeaderId(leaderId: UUID): List<DepartmentEntity>

}
