package com.eggetteluo.oasystem.user.repository

import com.eggetteluo.oasystem.user.entity.UserEntity
import com.eggetteluo.oasystem.user.enums.UserStatus
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import java.time.LocalDateTime
import java.util.UUID

/**
 * 用户数据仓储
 */
interface UserRepository : JpaRepository<UserEntity, UUID> {

    /**
     * 按账号查询用户
     *
     * 登录时使用。
     *
     * @param username 账号
     * @return 匹配的用户，不存在时返回 null
     */
    fun findByUsername(username: String): UserEntity?

    /**
     * 按工号查询用户
     *
     * @param employeeNo 工号
     * @return 匹配的用户，不存在时返回 null
     */
    fun findByEmployeeNo(employeeNo: String): UserEntity?

    /**
     * 按手机号查询用户
     *
     * 手机号唯一，创建和更新时用于重复校验。
     *
     * @param phone 手机号
     * @return 匹配的用户，不存在时返回 null
     */
    fun findByPhone(phone: String): UserEntity?

    /**
     * 查询全部用户，并预加载所属部门
     *
     * @return 用户列表
     */
    @EntityGraph(attributePaths = ["department"])
    override fun findAll(): List<UserEntity>

    /**
     * 查询未软删除的用户，并预加载所属部门
     *
     * @return 用户列表
     */
    @EntityGraph(attributePaths = ["department"])
    fun findAllByDeletedAtIsNull(): List<UserEntity>

    /**
     * 判断账号是否已存在
     *
     * @param username 账号
     * @return 已存在返回 true
     */
    fun existsByUsername(username: String): Boolean

    /**
     * 分页查询有效在职员工
     *
     * 只查询在考勤日期结束前已经创建的员工，
     * 避免将当天凌晨新建的员工算入前一天的缺勤。
     */
    fun findAllByStatusAndDeletedAtIsNullAndCreatedAtLessThanOrderByIdAsc(
        status: UserStatus,
        createdAt: LocalDateTime,
        pageable: Pageable
    ): Page<UserEntity>

}
