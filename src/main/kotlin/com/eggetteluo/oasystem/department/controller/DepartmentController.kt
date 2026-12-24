package com.eggetteluo.oasystem.department.controller

import com.eggetteluo.oasystem.common.response.ApiResponse
import com.eggetteluo.oasystem.department.dto.CreateDeptRequest
import com.eggetteluo.oasystem.department.dto.DepartmentTreeResponse
import com.eggetteluo.oasystem.department.dto.DeptResponse
import com.eggetteluo.oasystem.department.dto.UpdateDeptLeaderRequest
import com.eggetteluo.oasystem.department.service.DepartmentService
import jakarta.validation.Valid
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/**
 * 部门管理控制器
 *
 * 提供部门的创建、列表、树形结构、详情查询和负责人修改接口。
 */
@RestController
@RequestMapping("/api/department")
class DepartmentController(
    private val departmentService: DepartmentService
) {

    /**
     * 创建部门
     *
     * @param request 创建部门请求
     * @return 新建部门信息
     */
    @PostMapping("/create")
    @PreAuthorize("hasAuthority('department:create')")
    fun create(@Valid @RequestBody request: CreateDeptRequest): ApiResponse<DeptResponse> {
        return ApiResponse.success(departmentService.createDept(request))
    }

    /**
     * 查询部门列表
     *
     * @return 全部部门（平铺结构）
     */
    @GetMapping("/list")
    @PreAuthorize("hasAuthority('department:read')")
    fun getAll(): ApiResponse<List<DeptResponse>> {
        return ApiResponse.success(departmentService.getAllDepts())
    }

    /**
     * 部门树形查询
     *
     * 返回顶级部门及其子部门，子节点挂在 children 中。
     *
     * @return 部门树
     */
    @GetMapping("/tree")
    @PreAuthorize("hasAuthority('department:read')")
    fun tree(): ApiResponse<List<DepartmentTreeResponse>> {
        return ApiResponse.success(departmentService.getDepartmentTree())
    }

    /**
     * 查询部门详情
     *
     * @param id 部门 ID
     * @return 部门信息
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('department:read')")
    fun getById(@PathVariable id: UUID): ApiResponse<DeptResponse> {
        return ApiResponse.success(departmentService.getDeptById(id))
    }

    /**
     * 修改部门负责人
     *
     * leaderId 为空时解除负责人。
     *
     * @param id 部门 ID
     * @param request 修改负责人请求
     * @return 更新后的部门信息
     */
    @PutMapping("/{id}/leader")
    @PreAuthorize("hasAuthority('department:update')")
    fun updateLeader(
        @PathVariable id: UUID,
        @Valid @RequestBody request: UpdateDeptLeaderRequest
    ): ApiResponse<DeptResponse> {
        return ApiResponse.success(departmentService.updateLeader(id, request))
    }

}