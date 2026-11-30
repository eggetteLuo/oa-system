package com.eggetteluo.oasystem.user.service

import com.eggetteluo.oasystem.auth.service.CurrentUserService
import com.eggetteluo.oasystem.common.exception.BusinessException
import com.eggetteluo.oasystem.common.service.EmployeeNoService
import com.eggetteluo.oasystem.datascope.enums.DataResource
import com.eggetteluo.oasystem.datascope.enums.DataScopeType
import com.eggetteluo.oasystem.datascope.service.DataScopeService
import com.eggetteluo.oasystem.department.repository.DepartmentRepository
import com.eggetteluo.oasystem.role.repository.RoleRepository
import com.eggetteluo.oasystem.user.dto.CreateUserRequest
import com.eggetteluo.oasystem.user.dto.UserResponse
import com.eggetteluo.oasystem.user.entity.UserEntity
import com.eggetteluo.oasystem.user.enums.UserStatus
import com.eggetteluo.oasystem.user.repository.UserRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.util.*

@Service
class UserService(
    private val userRepository: UserRepository,
    private val departmentRepository: DepartmentRepository,
    private val roleRepository: RoleRepository,
    private val employeeNoService: EmployeeNoService,
    private val passwordEncoder: PasswordEncoder,
    private val currentUserService: CurrentUserService,
    private val dataScopeService: DataScopeService
) {

    @Transactional
    fun createUser(request: CreateUserRequest): UserResponse {
        // 校验唯一性
        if (userRepository.findByUsername(request.username) != null) {
            throw BusinessException(400, "该账户已存在")
        }

        // 手机号唯一
        request.phone?.let { phone ->
            if (userRepository.findByPhone(phone) != null) {
                throw BusinessException(400, "该手机号已被使用")
            }
        }

        // 校验部门
        val dept = departmentRepository.findById(request.departmentId)
            .orElseThrow { BusinessException(404, "部门不存在") }

        // 检查当前用户是否有权限在该部门创建用户
        ensureDepartmentAccessible(request.departmentId)

        // 查询默认角色：普通员工
        val defaultRole = roleRepository.findByCode("EMPLOYEE")
            ?.takeIf { it.enabled }
            ?: throw BusinessException(500, "默认角色 EMPLOYEE 不存在或已禁用")

        // 获取默认角色 ID
        val roleId = defaultRole.id
            ?: throw BusinessException(500, "默认角色 ID 不存在")

        // 初始化工号年度
        val year = LocalDateTime.now().year
        employeeNoService.initializeYear(year)

        // 构建并保存用户
        val user = UserEntity(
            employeeNo = employeeNoService.generateEmployeeNo(),
            username = request.username,
            password = passwordEncoder.encode(request.password) ?: "", // 核心：加密
            realName = request.realName,
            email = request.email,
            phone = request.phone,
            departmentId = request.departmentId,
            roleId = roleId
        )

        val saved = userRepository.save(user)
        return mapToResponse(saved)
    }

    @Transactional(readOnly = true)
    fun getAllUsers(): List<UserResponse> {
        // 查询当前用户针对 User 资源的数据权限
        val scope = dataScopeService.getDataScope(DataResource.USER)

        // 根据数据权限选择查询方式
        val users = when (scope.scopeType) {
            DataScopeType.ALL -> userRepository.findAll()

            DataScopeType.SELF -> {
                userRepository.findAllById(listOf(scope.userId))
            }

            DataScopeType.MANAGED_DEPARTMENTS -> {
                // 没有负责的部门，直接返回空列表
                if (scope.departmentIds.isEmpty()) {
                    emptyList()
                } else {
                    userRepository.findAllByDepartmentIdIn(scope.departmentIds)
                }
            }
        }

        return users.map { mapToResponse(it) }
    }

    /**
     * 查询当前登录用户资料
     */
    @Transactional(readOnly = true)
    fun getCurrentUser(): UserResponse {
        val userId = currentUserService.getCurrentUserId()
        val user = userRepository.findByIdOrNull(userId) ?: throw BusinessException(400, "用户不存在")
        return mapToResponse(user)
    }

    /**
     * 查询用户是否存在
     */
    fun existsByUsername(username: String): Boolean {
        return userRepository.existsByUsername(username)
    }

    /**
     * 创建超级管理员用户
     */
    @Transactional
    fun createInitialAdmin(
        password: String,
        departmentId: UUID,
        roleId: UUID
    ): String? {
        if (userRepository.existsByUsername("admin")) {
            return null
        }

        // 查询角色
        val role = roleRepository.findByIdOrNull(roleId) ?: throw BusinessException(400, "角色不存在")
        if (role.code != "ADMIN" || !role.enabled) {
            throw BusinessException(400, "超级管理员必须绑定有效的 ADMIN 角色")
        }

        // 查询所属部门
        val department = departmentRepository.findById(departmentId)
            .orElseThrow {
                BusinessException(404, "系统管理部不存在")
            }

        // 自动生成年度工号
        val employeeNo = employeeNoService.generateEmployeeNo()

        // 创建超级管理员
        val adminUser = UserEntity(
            employeeNo = employeeNo,
            username = "admin",
            password = passwordEncoder.encode(password) ?: "",
            realName = "超级管理员",
            status = UserStatus.ACTIVE,
            departmentId = department.id!!,
            roleId = roleId
        )

        userRepository.save(adminUser)

        return employeeNo
    }

    private fun mapToResponse(user: UserEntity): UserResponse {
        return UserResponse(
            id = user.id!!,
            employeeNo = user.employeeNo,
            username = user.username,
            realName = user.realName,
            email = user.email,
            phone = user.phone,
            status = user.status,
            departmentId = user.departmentId,
            createdAt = user.createdAt
        )
    }

    /**
     * 检查当前用户是否有权限在指定部门创建用户
     */
    private fun ensureDepartmentAccessible(
        departmentId: UUID
    ) {
        val scope = dataScopeService.getDataScope(
            DataResource.USER
        )

        when (scope.scopeType) {

            DataScopeType.ALL -> {
                // ALL：允许在任意有效部门创建用户
            }

            DataScopeType.SELF -> {
                throw BusinessException(
                    403,
                    "当前数据权限不允许创建用户"
                )
            }

            DataScopeType.MANAGED_DEPARTMENTS -> {
                if (departmentId !in scope.departmentIds) {
                    throw BusinessException(
                        403,
                        "无权在该部门创建用户"
                    )
                }
            }
        }
    }

}