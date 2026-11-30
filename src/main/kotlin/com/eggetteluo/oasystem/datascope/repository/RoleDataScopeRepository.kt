package com.eggetteluo.oasystem.datascope.repository

import com.eggetteluo.oasystem.datascope.entity.RoleDataScopeEntity
import com.eggetteluo.oasystem.datascope.enums.DataResource
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface RoleDataScopeRepository : JpaRepository<RoleDataScopeEntity, UUID> {

    /**
     * 查询角色所有数据权限配置
     */
    fun findAllByRoleIdAndDeletedAtIsNull(
        roleId: UUID
    ): List<RoleDataScopeEntity>

    /**
     * 查询角色指定资源的数据权限
     */
    fun findByRoleIdAndResourceCodeAndDeletedAtIsNull(
        roleId: UUID,
        resourceCode: DataResource
    ): RoleDataScopeEntity?

}