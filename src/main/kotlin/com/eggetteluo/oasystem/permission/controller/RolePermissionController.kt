package com.eggetteluo.oasystem.permission.controller

import com.eggetteluo.oasystem.common.response.ApiResponse
import com.eggetteluo.oasystem.permission.dto.PermissionResponse
import com.eggetteluo.oasystem.permission.dto.UpdateRolePermissionsRequest
import com.eggetteluo.oasystem.permission.service.RolePermissionService
import jakarta.validation.Valid
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/**
 * 角色权限管理控制器
 *
 * 负责查看和整体替换某个角色拥有的权限，路径中的 roleId 指定操作对象。
 */
@RestController
@RequestMapping("/api/role/{roleId}/permissions")
class RolePermissionController(
    private val rolePermissionService: RolePermissionService
) {

    /**
     * 查询角色拥有的权限
     *
     * @param roleId 角色 ID
     * @return 该角色已分配的权限列表
     */
    @GetMapping("/list")
    @PreAuthorize("hasAuthority('role:permission:read')")
    fun getRolePermissions(
        @PathVariable roleId: UUID
    ): ApiResponse<List<PermissionResponse>> {
        return ApiResponse.success(
            rolePermissionService.getRolePermissions(roleId)
        )
    }

    /**
     * 整体替换角色权限
     *
     * 以前端提交的权限 ID 集合为准，先清空原有分配再整体写入。
     *
     * @param roleId 角色 ID
     * @param request 更新角色权限请求
     * @return 替换后的权限列表
     */
    @PutMapping("/update")
    @PreAuthorize("hasAuthority('role:permission:assign')")
    fun replaceRolePermissions(
        @PathVariable roleId: UUID,
        @Valid @RequestBody request: UpdateRolePermissionsRequest
    ): ApiResponse<List<PermissionResponse>> {
        return ApiResponse.success(
            rolePermissionService.replaceRolePermissions(roleId, request)
        )
    }

}