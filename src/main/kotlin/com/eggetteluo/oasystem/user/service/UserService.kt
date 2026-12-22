package com.eggetteluo.oasystem.user.service

import com.eggetteluo.oasystem.common.exception.BusinessException
import com.eggetteluo.oasystem.common.service.EmployeeNoService
import com.eggetteluo.oasystem.department.repository.DepartmentRepository
import com.eggetteluo.oasystem.role.entity.RoleEntity
import com.eggetteluo.oasystem.role.repository.RoleRepository
import com.eggetteluo.oasystem.user.dto.CreateUserRequest
import com.eggetteluo.oasystem.user.dto.UpdateUserRequest
import com.eggetteluo.oasystem.user.dto.UserResponse
import com.eggetteluo.oasystem.user.dto.UserRoleSummary
import com.eggetteluo.oasystem.user.entity.UserEntity
import com.eggetteluo.oasystem.user.entity.UserRoleEntity
import com.eggetteluo.oasystem.user.enums.UserStatus
import com.eggetteluo.oasystem.user.repository.UserRepository
import com.eggetteluo.oasystem.user.repository.UserRoleRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.util.UUID

/**
 * 用户服务
 *
 * 负责用户的创建、查询、更新和软删除，工号由 EmployeeNoService 统一发放；
 * 用户与角色的绑定关系保存在 sys_user_role 中，一个用户可以绑定多个角色。
 */
@Service
class UserService(
    private val userRepository: UserRepository,
    private val userRoleRepository: UserRoleRepository,
    private val departmentRepository: DepartmentRepository,
    private val roleRepository: RoleRepository,
    private val employeeNoService: EmployeeNoService,
    private val passwordEncoder: PasswordEncoder
) {

    /**
     * 创建用户
     *
     * 校验账号和手机号唯一后，生成工号并写入角色绑定；
     * 未指定角色时默认绑定 EMPLOYEE。
     *
     * @param request 创建用户请求
     * @return 新建用户信息
     */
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

        // 解析角色：未传则绑定默认角色 EMPLOYEE
        val roles = if (request.roleIds == null) {
            val defaultRole = roleRepository.findByCode("EMPLOYEE")
                ?.takeIf { it.enabled }
                ?: throw BusinessException(500, "默认角色 EMPLOYEE 不存在或已禁用")
            listOf(defaultRole)
        } else {
            resolveRoles(request.roleIds)
        }

        // 初始化工号年度
        val year = LocalDateTime.now().year
        employeeNoService.initializeYear(year)

        // 构建并保存用户
        val user = UserEntity(
            employeeNo = employeeNoService.generateEmployeeNo(),
            username = request.username,
            password = passwordEncoder.encode(request.password) ?: "", // 入库前加密
            realName = request.realName,
            email = request.email,
            phone = request.phone,
            department = dept
        )

        val saved = userRepository.save(user)

        // 写入角色绑定
        val userId = requireNotNull(saved.id) {
            "用户 ID 尚未生成"
        }
        bindRoles(userId, roles)

        return mapToResponse(saved, roles)
    }

    /**
     * 查询用户列表
     *
     * 只返回未被软删除的用户，角色一次性批量取回，避免逐个用户查询。
     *
     * @return 用户列表
     */
    @Transactional(readOnly = true)
    fun getAllUsers(): List<UserResponse> {
        val users = userRepository.findAllByDeletedAtIsNull()
        val rolesByUser = loadRolesByUserIds(users.mapNotNull { it.id })
        return users.map { mapToResponse(it, rolesByUser[it.id].orEmpty()) }
    }

    /**
     * 查询当前登录用户资料
     *
     * @param username 当前登录账号
     * @return 用户资料
     */
    @Transactional(readOnly = true)
    fun getCurrentUser(username: String): UserResponse {
        val user = userRepository.findByUsername(username)
        if (user == null || user.deletedAt != null) {
            throw BusinessException(404, "用户不存在")
        }
        val userId = requireNotNull(user.id) {
            "用户 ID 尚未生成"
        }
        val roles = loadRolesByUserIds(listOf(userId))[userId].orEmpty()
        return mapToResponse(user, roles)
    }

    /**
     * 更新用户资料
     *
     * 字段传 null 表示不修改，邮箱和手机号传空字符串表示清空；
     * 部门、角色都会先校验存在性，手机号需保证唯一。
     *
     * @param id 用户 ID
     * @param request 更新用户请求
     * @return 更新后的用户信息
     */
    @Transactional
    fun updateUser(id: UUID, request: UpdateUserRequest): UserResponse {
        val user = getActiveUser(id)

        // 手机号唯一（排除自己）
        val phone = request.phone?.trim()?.takeIf { it.isNotEmpty() }
        if (request.phone != null) {
            phone?.let {
                val existing = userRepository.findByPhone(it)
                if (existing != null && existing.id != id) {
                    throw BusinessException(400, "该手机号已被使用")
                }
            }
        }

        // 部门校验
        val department = request.departmentId?.let {
            departmentRepository.findById(it)
                .orElseThrow { BusinessException(404, "部门不存在") }
        }

        // 角色校验，传 null 表示不修改
        val roles = request.roleIds?.let { resolveRoles(it) }

        user.realName = request.realName.trim()
        // 传 null 不修改，传空字符串清空
        if (request.email != null) {
            user.email = request.email.trim().takeIf { it.isNotEmpty() }
        }
        if (request.phone != null) {
            user.phone = phone
        }
        department?.let { user.department = it }
        request.status?.let { newStatus ->
            if (user.status != newStatus) {
                user.status = newStatus
                user.statusChangedAt = LocalDateTime.now()
            }
        }

        // 角色整体替换：先清空旧绑定再写入新绑定
        roles?.let {
            userRoleRepository.deleteAllByUserId(id)
            userRoleRepository.flush()
            bindRoles(id, it)
        }

        val saved = userRepository.save(user)
        val effectiveRoles = roles ?: loadRolesByUserIds(listOf(id))[id].orEmpty()

        return mapToResponse(saved, effectiveRoles)
    }

    /**
     * 删除用户（软删除）
     *
     * 只标记 deletedAt，保留历史数据；删除后无法登录，也无法再被查询到。
     *
     * @param id 用户 ID
     */
    @Transactional
    fun deleteUser(id: UUID) {
        val user = getActiveUser(id)

        user.deletedAt = LocalDateTime.now()
        userRepository.save(user)
    }

    /**
     * 判断账号是否已存在
     *
     * @param username 账号
     * @return 已存在返回 true
     */
    fun existsByUsername(username: String): Boolean {
        return userRepository.existsByUsername(username)
    }

    /**
     * 查询用户已绑定的角色
     *
     * @param userId 用户 ID
     * @return 角色摘要列表，按编码升序
     */
    @Transactional(readOnly = true)
    fun getUserRoles(userId: UUID): List<UserRoleSummary> {
        getActiveUser(userId)
        return loadRolesByUserIds(listOf(userId))[userId].orEmpty().map { toRoleSummary(it) }
    }

    /**
     * 整体替换用户的角色
     *
     * 提交的角色集合即为最终绑定结果，至少要保留一个角色。
     *
     * @param userId 用户 ID
     * @param roleIds 角色 ID 列表
     * @return 替换后的角色摘要列表
     */
    @Transactional
    fun updateUserRoles(userId: UUID, roleIds: List<UUID>): List<UserRoleSummary> {
        getActiveUser(userId)

        val roles = resolveRoles(roleIds)

        userRoleRepository.deleteAllByUserId(userId)
        userRoleRepository.flush()
        bindRoles(userId, roles)

        return roles.map { toRoleSummary(it) }
    }

    /**
     * 创建超级管理员用户
     *
     * 仅在 admin 账号不存在时创建，工号按当年序号自动生成。
     *
     * @param password 初始密码，入库前会做 BCrypt 加密
     * @param departmentId 所属部门 ID
     * @param roleId ADMIN 角色 ID，必须是启用状态的 ADMIN 角色
     * @return 新生成的工号，账号已存在时返回 null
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
            department = department
        )

        val saved = userRepository.save(adminUser)

        // 绑定 ADMIN 角色
        val userId = requireNotNull(saved.id) {
            "用户 ID 尚未生成"
        }
        bindRoles(userId, listOf(role))

        return employeeNo
    }

    /**
     * 校验并解析角色
     *
     * 去重后逐个校验存在性、启用状态和删除标记，任何角色不合法都不会写入绑定。
     *
     * @param roleIds 角色 ID 列表
     * @return 角色实体列表，按编码升序
     */
    private fun resolveRoles(roleIds: Collection<UUID>): List<RoleEntity> {
        val distinctIds = roleIds.distinct()
        if (distinctIds.isEmpty()) {
            throw BusinessException(400, "请至少选择一个角色")
        }

        val roles = roleRepository.findAllById(distinctIds)
        if (roles.size != distinctIds.size) {
            throw BusinessException(404, "角色不存在")
        }

        roles.forEach {
            if (!it.enabled || it.deletedAt != null) {
                throw BusinessException(400, "该角色已被禁用")
            }
        }

        return roles.sortedBy { it.code }
    }

    /**
     * 写入角色绑定
     *
     * @param userId 用户 ID
     * @param roles 角色实体列表
     */
    private fun bindRoles(userId: UUID, roles: List<RoleEntity>) {
        val bindings = roles.map {
            UserRoleEntity(
                userId = userId,
                roleId = requireNotNull(it.id) {
                    "角色 ID 尚未生成"
                }
            )
        }
        userRoleRepository.saveAll(bindings)
    }

    /**
     * 批量加载用户的角色
     *
     * 一次取回全部绑定与角色详情，结果中只包含仍然存在的角色。
     *
     * @param userIds 用户 ID 集合
     * @return 用户 ID 到角色列表的映射，没有绑定的用户不会出现在结果中
     */
    private fun loadRolesByUserIds(userIds: Collection<UUID>): Map<UUID, List<RoleEntity>> {
        if (userIds.isEmpty()) {
            return emptyMap()
        }

        val bindings = userRoleRepository.findAllByUserIdIn(userIds)
        if (bindings.isEmpty()) {
            return emptyMap()
        }

        val roles = roleRepository.findAllById(bindings.map { it.roleId }.distinct())
            .associateBy { it.id }

        return bindings.groupBy { it.userId }
            .mapValues { (_, items) ->
                items.mapNotNull { roles[it.roleId] }.sortedBy { it.code }
            }
    }

    /**
     * 查询未删除的用户
     *
     * 不存在或已被软删除统一按 404 处理，避免暴露记录曾经存在。
     *
     * @param id 用户 ID
     * @return 用户实体
     */
    private fun getActiveUser(id: UUID): UserEntity {
        val user = userRepository.findByIdOrNull(id)
            ?: throw BusinessException(404, "用户不存在")
        if (user.deletedAt != null) {
            throw BusinessException(404, "用户不存在")
        }
        return user
    }

    /**
     * 实体转响应对象
     *
     * @param user 用户实体
     * @param roles 用户已绑定的角色
     * @return 用户响应
     */
    private fun mapToResponse(user: UserEntity, roles: List<RoleEntity>): UserResponse {
        return UserResponse(
            id = user.id!!,
            employeeNo = user.employeeNo,
            username = user.username,
            realName = user.realName,
            email = user.email,
            phone = user.phone,
            status = user.status,
            roles = roles.map { toRoleSummary(it) },
            departmentName = user.department?.name,
            createdAt = user.createdAt
        )
    }

    /**
     * 角色实体转摘要
     *
     * @param role 角色实体
     * @return 角色摘要
     */
    private fun toRoleSummary(role: RoleEntity): UserRoleSummary {
        return UserRoleSummary(
            id = requireNotNull(role.id) {
                "角色 ID 尚未生成"
            },
            code = role.code,
            name = role.name
        )
    }

}
