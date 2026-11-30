package com.eggetteluo.oasystem.datascope.entity

import com.eggetteluo.oasystem.common.entity.BaseEntity
import com.eggetteluo.oasystem.datascope.enums.DataResource
import com.eggetteluo.oasystem.datascope.enums.DataScopeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.util.UUID

/**
 * 角色数据权限实体
 */
@Entity
@Table(
    name = "sys_role_data_scope",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_sys_role_data_scope_role_resource",
            columnNames = ["role_id", "resource_code"]
        )
    ]
)
class RoleDataScopeEntity(

    /**
     * 角色 ID
     */
    @Column(
        name = "role_id",
        nullable = false,
        updatable = false
    )
    var roleId: UUID = UUID(0, 0),

    /**
     * 业务资源编码
     * USER / DEPARTMENT
     */
    @Enumerated(EnumType.STRING)
    @Column(
        name = "resource_code",
        nullable = false,
        length = 50,
        updatable = false
    )
    var resourceCode: DataResource = DataResource.USER,

    /**
     * 数据权限范围
     * ALL / MANAGED_DEPARTMENTS / SELF
     */
    @Enumerated(EnumType.STRING)
    @Column(
        name = "scope_type",
        nullable = false,
        length = 40
    )
    var scopeType: DataScopeType = DataScopeType.SELF

) : BaseEntity()