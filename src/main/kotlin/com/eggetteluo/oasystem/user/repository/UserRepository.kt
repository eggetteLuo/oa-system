package com.eggetteluo.oasystem.user.repository

import com.eggetteluo.oasystem.user.entity.UserEntity
import com.eggetteluo.oasystem.user.enums.UserStatus
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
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
     * 按 ID 查询用户并加锁，用于串行化同一用户的补卡申请提交
     *
     * 必须在事务中调用。
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT u
        FROM UserEntity u
        WHERE u.id = :userId
        """
    )
    fun findByIdForUpdate(
        @Param("userId") userId: UUID
    ): UserEntity?

    /**
     * 查询指定部门集合下全部未软删除的员工
     *
     * 用于部门负责人查看所负责部门待初审的补卡申请。
     *
     * @param departmentIds 部门 ID 集合
     * @return 员工列表
     */
    @Query(
        """
        SELECT u
        FROM UserEntity u
        WHERE u.department.id IN :departmentIds
          AND u.deletedAt IS NULL
        """
    )
    fun findAllByDepartmentIdInAndDeletedAtIsNull(
        @Param("departmentIds") departmentIds: Collection<UUID>
    ): List<UserEntity>

    /**
     * 分页查询指定考勤日的结算候选人
     *
     * 候选人需满足以下条件：
     * 1. 在考勤日结束前已经创建，避免把次日新建的员工算入前一天；
     * 2. 考勤日当天尚未被软删除，或在考勤日当天及之后才被软删除；
     * 3. 当前仍在职，或在考勤日当天及之后状态才发生变更（例如当天离职）。
     *
     * 这样即使员工在考勤日之后被禁用、离职或删除，也不会漏掉当天应结算的考勤。
     */
    @Query(
        """
        SELECT u
        FROM UserEntity u
        WHERE u.createdAt < :createdAtBefore
          AND (u.deletedAt IS NULL OR u.deletedAt >= :dayStart)
          AND (
            u.status = :activeStatus
            OR (u.statusChangedAt IS NOT NULL AND u.statusChangedAt >= :dayStart)
          )
        ORDER BY u.id ASC
        """
    )
    fun findSettlementCandidates(
        @Param("activeStatus") activeStatus: UserStatus,
        @Param("createdAtBefore") createdAtBefore: LocalDateTime,
        @Param("dayStart") dayStart: LocalDateTime,
        pageable: Pageable
    ): Page<UserEntity>

}
