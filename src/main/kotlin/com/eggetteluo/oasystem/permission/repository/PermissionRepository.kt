package com.eggetteluo.oasystem.permission.repository

import com.eggetteluo.oasystem.permission.entity.PermissionEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

/**
 * 权限数据仓储
 */
interface PermissionRepository : JpaRepository<PermissionEntity, UUID> {

    /**
     * 按权限编码查询
     *
     * @param code 权限编码，如 user:create
     * @return 匹配的权限，不存在时返回 null
     */
    fun findByCode(code: String): PermissionEntity?

    /**
     * 判断权限编码是否已存在
     *
     * @param code 权限编码
     * @return 已存在返回 true
     */
    fun existsByCode(code: String): Boolean

}
