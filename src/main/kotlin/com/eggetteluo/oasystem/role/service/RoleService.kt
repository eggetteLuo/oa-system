package com.eggetteluo.oasystem.role.service

import com.eggetteluo.oasystem.common.exception.BusinessException
import com.eggetteluo.oasystem.role.dto.CreateRoleRequest
import com.eggetteluo.oasystem.role.dto.RoleResponse
import com.eggetteluo.oasystem.role.dto.UpdateRoleRequest
import com.eggetteluo.oasystem.role.entity.RoleEntity
import com.eggetteluo.oasystem.role.repository.RoleRepository
import com.eggetteluo.oasystem.user.repository.UserRoleRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.*

/**
 * 角色服务
 *
 * 内置角色（builtIn）不允许删除，ADMIN 角色不允许禁用，
 * 已绑定用户的角色也不能删除，避免出现用户指向空角色。
 */
@Service
class RoleService(
    private val roleRepository: RoleRepository,
    private val userRoleRepository: UserRoleRepository
) {

    companion object {
        private val ROLE_CODE_PATTERN = Regex("^[A-Z][A-Z0-9_]{0,49}$")
    }

    /**
     * 创建角色
     *
     * 编码统一转为大写后按「大写字母开头，仅含字母、数字和下划线」校验。
     *
     * @param request 创建角色请求
     * @return 新建角色信息
     */
    @Transactional
    fun create(request: CreateRoleRequest): RoleResponse {
        // 统一角色编码格式
        val code = request.code.trim().uppercase(Locale.ROOT)

        // 检查编码是否合法
        if (!ROLE_CODE_PATTERN.matches(code)) {
            throw BusinessException(400, "角色编码格式不正确")
        }

        // 创建角色
        val role = RoleEntity(
            code = code,
            name = request.name,
            description = request.description?.trim(),
            enabled = true,
            builtIn = false
        )

        val saved = roleRepository.save(role)

        return toResponse(saved)
    }

    /**
     * 查询角色列表
     *
     * @return 角色列表，按编码升序排列
     */
    @Transactional(readOnly = true)
    fun list(): List<RoleResponse> {

        return roleRepository.findAllByOrderByCodeAsc()
            .map { toResponse(it) }
    }

    /**
     * 查询角色详情
     *
     * @param id 角色 ID
     * @return 角色信息
     */
    @Transactional(readOnly = true)
    fun getById(id: UUID): RoleResponse {
        val role = roleRepository.findByIdOrNull(id) ?: throw BusinessException(404, "角色不存在")
        return toResponse(role)
    }

    /**
     * 更新角色
     *
     * 只允许修改名称、描述和启用状态，角色编码一经创建不可更改。
     *
     * @param id 角色 ID
     * @param request 更新角色请求
     * @return 更新后的角色信息
     */
    @Transactional
    fun update(id: UUID, request: UpdateRoleRequest): RoleResponse {
        val role = roleRepository.findByIdOrNull(id) ?: throw BusinessException(404, "角色不存在")

        // 超级管理员不能被禁用
        if (role.code == "ADMIN" && !request.enabled) {
            throw BusinessException(400, "超级管理员角色不允许禁用")
        }

        role.name = request.name.trim()
        role.description = request.description?.trim()
        role.enabled = request.enabled

        return toResponse(roleRepository.save(role))
    }

    /**
     * 删除角色
     *
     * 内置角色不可删除，仍有用户绑定的角色也不可删除；
     * 删除后清理残留的角色绑定，避免出现指向空角色的关联记录。
     *
     * @param id 角色 ID
     */
    @Transactional
    fun delete(id: UUID) {
        val role = roleRepository.findByIdOrNull(id) ?: throw BusinessException(404, "角色不存在")

        if (role.builtIn) {
            throw BusinessException(400, "内置角色不允许删除")
        }

        // 检查是否有用户绑定该角色（已软删除的用户不计入）
        val userCount = userRoleRepository.countDistinctUserByRoleId(id)
        if (userCount > 0) {
            throw BusinessException(400, "该角色下还有 $userCount 个用户，无法删除")
        }

        // 清理已软删除用户留下的绑定记录
        userRoleRepository.deleteAllByRoleId(id)

        roleRepository.delete(role)
    }

    /**
     * 根据角色编码获取角色 ID
     *
     * 供初始化等场景按编码反查，角色不存在或已禁用时直接报错。
     *
     * @param code 角色编码
     * @return 角色 ID
     */
    @Transactional(readOnly = true)
    fun getRoleIdByCode(code: String): UUID {
        val role = roleRepository.findByCode(code)
            ?: throw BusinessException(500, "系统角色不存在：$code")
        if (!role.enabled) {
            throw BusinessException(500, "系统角色已被禁用：$code")
        }
        return requireNotNull(role.id)
    }

    /**
     * 实体转响应对象
     *
     * 顺带统计该角色下未软删除的用户数，一个用户绑定多个角色时只计一次。
     *
     * @param role 角色实体
     * @return 角色响应
     */
    private fun toResponse(role: RoleEntity): RoleResponse {
        val roleId = requireNotNull(role.id) {
            "角色 ID 尚未生成"
        }

        return RoleResponse(
            id = roleId,
            code = role.code,
            name = role.name,
            description = role.description,
            enabled = role.enabled,
            builtIn = role.builtIn,
            userCount = userRoleRepository.countDistinctUserByRoleId(roleId),
            createdAt = role.createdAt
        )
    }

}