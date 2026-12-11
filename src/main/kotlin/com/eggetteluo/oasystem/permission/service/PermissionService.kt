package com.eggetteluo.oasystem.permission.service

import com.eggetteluo.oasystem.common.exception.BusinessException
import com.eggetteluo.oasystem.permission.dto.PermissionResponse
import com.eggetteluo.oasystem.permission.entity.PermissionEntity
import com.eggetteluo.oasystem.permission.repository.PermissionRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * 权限服务
 *
 * 只提供权限的读取能力，权限数据由初始化脚本维护。
 */
@Service
class PermissionService(
    private val permissionRepository: PermissionRepository
) {

    /**
     * 查询权限列表
     *
     * @return 权限列表，按编码升序排列
     */
    @Transactional(readOnly = true)
    fun list(): List<PermissionResponse> {
        return permissionRepository.findAll()
            .sortedBy { it.code }
            .map { mapToResponse(it) }
    }

    /**
     * 根据 ID 查询权限详情
     *
     * @param id 权限 ID
     * @return 权限信息
     */
    @Transactional(readOnly = true)
    fun getById(id: UUID): PermissionResponse {
        val permission = permissionRepository.findByIdOrNull(id) ?: throw BusinessException(404, "权限不存在")
        return mapToResponse(permission)
    }

    /**
     * 实体转响应对象
     *
     * @param permission 权限实体
     * @return 权限响应
     */
    private fun mapToResponse(
        permission: PermissionEntity
    ): PermissionResponse {
        return PermissionResponse(
            id = permission.id!!,
            code = permission.code,
            name = permission.name,
            description = permission.description,
            enabled = permission.enabled,
            builtIn = permission.builtIn
        )
    }

}