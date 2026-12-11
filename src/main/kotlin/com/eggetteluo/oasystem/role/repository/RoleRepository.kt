package com.eggetteluo.oasystem.role.repository

import com.eggetteluo.oasystem.role.entity.RoleEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

/**
 * 角色数据仓储
 */
interface RoleRepository : JpaRepository<RoleEntity, UUID> {

    /**
     * 根据角色编码查询
     *
     * @param code 角色编码
     * @return 匹配的角色，不存在时返回 null
     */
    fun findByCode(code: String): RoleEntity?

    /**
     * 判断角色编码是否已存在
     *
     * @param code 角色编码
     * @return 已存在返回 true
     */
    fun existsByCode(code: String): Boolean

    /**
     * 查询全部角色，按编码升序排列
     *
     * @return 角色列表
     */
    fun findAllByOrderByCodeAsc(): List<RoleEntity>

}