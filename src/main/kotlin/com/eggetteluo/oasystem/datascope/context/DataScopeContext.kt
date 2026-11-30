package com.eggetteluo.oasystem.datascope.context

import com.eggetteluo.oasystem.datascope.enums.DataResource
import com.eggetteluo.oasystem.datascope.enums.DataScopeType
import java.util.UUID

/**
 * 数据权限上下文
 */
data class DataScopeContext(

    /**
     * 业务资源
     */
    val resource: DataResource,

    /**
     * 数据权限范围
     */
    val scopeType: DataScopeType,

    /**
     * 当前用户 ID
     */
    val userId: UUID,

    /**
     * 当前角色 ID
     */
    val roleId: UUID,

    /**
     * 当前用户可访问的部门 ID 集合
     *
     * 只有 MANAGED_DEPARTMENTS 类型需要计算。
     */
    val departmentIds: Set<UUID> = emptySet() // 为空不一定代表没有数据权限

)
