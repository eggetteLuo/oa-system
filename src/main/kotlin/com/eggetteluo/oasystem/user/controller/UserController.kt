package com.eggetteluo.oasystem.user.controller

import com.eggetteluo.oasystem.common.response.ApiResponse
import com.eggetteluo.oasystem.user.dto.CreateUserRequest
import com.eggetteluo.oasystem.user.dto.UpdateUserRequest
import com.eggetteluo.oasystem.user.dto.UpdateUserRolesRequest
import com.eggetteluo.oasystem.user.dto.UserResponse
import com.eggetteluo.oasystem.user.dto.UserRoleSummary
import com.eggetteluo.oasystem.user.service.UserService
import jakarta.validation.Valid
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.*
import java.util.UUID

/**
 * 用户管理控制器
 *
 * 提供用户的创建、查询、更新、删除以及角色分配接口，
 * 每个接口通过 @PreAuthorize 校验权限编码。
 */
@RestController
@RequestMapping("/api/user")
class UserController(
    private val userService: UserService
) {
    /**
     * 创建用户
     *
     * @param request 创建用户请求
     * @return 新建用户信息
     */
    @PostMapping("/create")
    @PreAuthorize("hasAuthority('user:create')")
    fun createUser(@Valid @RequestBody request: CreateUserRequest): ApiResponse<UserResponse> {
        return ApiResponse.success(userService.createUser(request))
    }

    /**
     * 查询用户列表
     *
     * @return 未被软删除的用户列表
     */
    @GetMapping("/list")
    @PreAuthorize("hasAuthority('user:read')")
    fun getAllUsers(): ApiResponse<List<UserResponse>> {
        return ApiResponse.success(userService.getAllUsers())
    }

    /**
     * 查询当前登录用户资料
     *
     * 账号取自 SecurityContext，不接受前端传入，避免查到他人资料。
     *
     * @param authentication 当前登录认证信息
     * @return 当前登录用户资料
     */
    @GetMapping("/me")
    @PreAuthorize("hasAuthority('user:profile:read')")
    fun getCurrentUser(authentication: Authentication): ApiResponse<UserResponse> {
        return ApiResponse.success(userService.getCurrentUser(authentication.name))
    }

    /**
     * 更新用户信息
     *
     * @param id 用户 ID
     * @param request 更新用户请求
     * @return 更新后的用户信息
     */
    @PutMapping("/update/{id}")
    @PreAuthorize("hasAuthority('user:update')")
    fun updateUser(
        @PathVariable id: UUID,
        @Valid @RequestBody request: UpdateUserRequest
    ): ApiResponse<UserResponse> {
        return ApiResponse.success(userService.updateUser(id, request))
    }

    /**
     * 删除用户（软删除）
     *
     * @param id 用户 ID
     * @return 统一响应对象
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('user:delete')")
    fun deleteUser(
        @PathVariable id: UUID
    ): ApiResponse<Unit> {
        userService.deleteUser(id)
        return ApiResponse.success(Unit)
    }

    /**
     * 查询用户已绑定的角色
     *
     * @param id 用户 ID
     * @return 角色摘要列表
     */
    @GetMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('user:role:read')")
    fun getUserRoles(
        @PathVariable id: UUID
    ): ApiResponse<List<UserRoleSummary>> {
        return ApiResponse.success(userService.getUserRoles(id))
    }

    /**
     * 替换用户角色
     *
     * 提交的角色集合即为最终绑定结果，至少要保留一个角色。
     *
     * @param id 用户 ID
     * @param request 更新角色请求
     * @return 替换后的角色摘要列表
     */
    @PutMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('user:role:assign')")
    fun updateUserRoles(
        @PathVariable id: UUID,
        @Valid @RequestBody request: UpdateUserRolesRequest
    ): ApiResponse<List<UserRoleSummary>> {
        return ApiResponse.success(userService.updateUserRoles(id, request.roleIds))
    }

}
