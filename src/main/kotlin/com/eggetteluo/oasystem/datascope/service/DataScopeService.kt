package com.eggetteluo.oasystem.datascope.service

import com.eggetteluo.oasystem.auth.service.CurrentUserService
import com.eggetteluo.oasystem.datascope.context.DataScopeContext
import com.eggetteluo.oasystem.datascope.enums.DataResource
import com.eggetteluo.oasystem.datascope.enums.DataScopeType
import com.eggetteluo.oasystem.datascope.repository.RoleDataScopeRepository
import com.eggetteluo.oasystem.department.repository.DepartmentRepository
import org.springframework.security.access.AccessDeniedException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class DataScopeService(
    private val currentUserService: CurrentUserService,
    private val roleDataScopeRepository: RoleDataScopeRepository,
    private val departmentRepository: DepartmentRepository
) {

    /**
     * 获取当前用户指定业务资源的数据权限
     */
    @Transactional(readOnly = true)
    fun getDataScope(resource: DataResource): DataScopeContext {
        // 获取当前登录用户
        val currentUser = currentUserService.getCurrentUser()

        // 查询当前角色针对该资源数据的权限配置
        val roleDataScope = roleDataScopeRepository.findByRoleIdAndResourceCodeAndDeletedAtIsNull(
            roleId = currentUser.roleId,
            resourceCode = resource
        ) ?: throw AccessDeniedException("当前角色没有配置 ${resource.name} 资源的数据访问权限")

        // 根据数据范围计算可访问的部门
        val departmentIds = when (roleDataScope.scopeType) {
            // 全部数据，不需要部门限制
            DataScopeType.ALL -> emptySet()

            // 仅本人数据
            DataScopeType.SELF -> {
                if (resource != DataResource.USER) {
                    throw AccessDeniedException(
                        "SELF 数据范围目前仅支持用户资源"
                    )
                }

                emptySet()
            }

            // 当前用户负责的部门及其所有下级部门
            DataScopeType.MANAGED_DEPARTMENTS -> {
                departmentRepository.findManagedDepartmentIds(currentUser.userId).toSet()
            }
        }

        // 返回统一的数据权限上下文
        return DataScopeContext(
            resource = resource,
            departmentIds = departmentIds,
            scopeType = roleDataScope.scopeType,
            userId = currentUser.userId,
            roleId = currentUser.roleId
        )
    }

}