package com.eggetteluo.oasystem.role.controller

import com.eggetteluo.oasystem.common.response.ApiResponse
import com.eggetteluo.oasystem.role.dto.CreateRoleRequest
import com.eggetteluo.oasystem.role.dto.RoleResponse
import com.eggetteluo.oasystem.role.dto.UpdateRoleRequest
import com.eggetteluo.oasystem.role.service.RoleService
import jakarta.validation.Valid
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/**
 * 角色管理控制器
 *
 * 提供角色的增删改查接口，内置角色由启动时的初始化逻辑写入。
 */
@RestController
@RequestMapping("/api/role")
class RoleController(
    private val roleService: RoleService
) {

    /**
     * 创建角色
     *
     * @param request 创建角色请求
     * @return 新建角色信息
     */
    @PostMapping("/create")
    @PreAuthorize("hasAuthority('role:create')")
    fun createRole(
        @Valid @RequestBody request: CreateRoleRequest
    ): ApiResponse<RoleResponse> {
        return ApiResponse.success(roleService.create(request))
    }

    /**
     * 查询角色列表
     *
     * @return 角色列表，按编码升序排列，附带各角色的用户数
     */
    @GetMapping("/list")
    @PreAuthorize("hasAuthority('role:read')")
    fun getRoleList(): ApiResponse<List<RoleResponse>> {
        return ApiResponse.success(roleService.list())
    }

    /**
     * 查询角色详情
     *
     * @param id 角色 ID
     * @return 角色信息
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('role:read')")
    fun getRole(
        @PathVariable id: UUID
    ): ApiResponse<RoleResponse> {
        return ApiResponse.success(roleService.getById(id))
    }

    /**
     * 更新角色
     *
     * @param id 角色 ID
     * @param request 更新角色请求
     * @return 更新后的角色信息
     */
    @PutMapping("/update/{id}")
    @PreAuthorize("hasAuthority('role:update')")
    fun updateRole(
        @PathVariable id: UUID,
        @Valid @RequestBody request: UpdateRoleRequest
    ): ApiResponse<RoleResponse> {
        return ApiResponse.success(roleService.update(id, request))
    }

    /**
     * 删除角色
     *
     * @param id 角色 ID
     * @return 统一响应对象
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('role:delete')")
    fun delete(
        @PathVariable id: UUID
    ): ApiResponse<Unit> {
        roleService.delete(id)
        return ApiResponse.success(Unit)
    }

}
