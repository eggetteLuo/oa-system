package com.eggetteluo.oasystem.user.controller

import com.eggetteluo.oasystem.common.response.ApiResponse
import com.eggetteluo.oasystem.user.dto.CreateUserRequest
import com.eggetteluo.oasystem.user.dto.UserResponse
import com.eggetteluo.oasystem.user.service.UserService
import jakarta.validation.Valid
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/user")
class UserController(
    private val userService: UserService
) {
    /**
     * 创建用户
     */
    @PostMapping("/create")
    @PreAuthorize("hasAuthority('user:create')")
    fun createUser(@Valid @RequestBody request: CreateUserRequest): ApiResponse<UserResponse> {
        return ApiResponse.success(userService.createUser(request))
    }

    /**
     * 查询用户列表
     */
    @GetMapping("/list")
    @PreAuthorize("hasAuthority('user:read')")
    fun getAllUsers(): ApiResponse<List<UserResponse>> {
        return ApiResponse.success(userService.getAllUsers())
    }

    /**
     * 查询当前登录用户资料
     */
    @GetMapping("/me")
    @PreAuthorize("hasAuthority('user:profile:read')")
    fun getCurrentUser(): ApiResponse<UserResponse> {
        return ApiResponse.success(userService.getCurrentUser())
    }

}