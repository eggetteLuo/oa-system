package com.eggetteluo.oasystem.user.entity

import com.eggetteluo.oasystem.common.entity.BaseEntity
import com.eggetteluo.oasystem.department.entity.DepartmentEntity
import com.eggetteluo.oasystem.user.enums.UserStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.LocalDateTime

/**
 * 系统用户实体
 *
 * 对应 sys_user 表，保存员工账号、密码和归属关系；
 * 角色不直接存在本表，通过 sys_user_role 与用户多对多关联。
 */
@Entity
@Table(name = "sys_user")
class UserEntity(

    /**
     * 工号
     *
     * 由 EmployeeNoService 按「EMP + 年份 + 四位序号」生成，全局唯一，创建后不可修改。
     */
    @Column(nullable = false, unique = true, length = 20, updatable = false)
    var employeeNo: String = "",

    /**
     * 登录账号，全局唯一
     */
    @Column(nullable = false, unique = true, length = 50)
    var username: String = "",

    /**
     * 登录密码
     *
     * 存 BCrypt 加密后的密文，不保存明文。
     */
    @Column(nullable = false)
    var password: String = "",

    /**
     * 真实姓名
     */
    @Column(nullable = false, length = 50)
    var realName: String = "",

    /**
     * 邮箱
     */
    @Column(length = 100)
    var email: String? = null,

    /**
     * 手机号，全局唯一
     */
    @Column(length = 20, unique = true)
    var phone: String? = null,

    /**
     * 用户状态
     *
     * 用 @Enumerated(EnumType.STRING) 指定按字符串存储，
     * 库里存 'ACTIVE' 这类可读值，而不是枚举序号。
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var status: UserStatus = UserStatus.ACTIVE,

    /**
     * 状态最近一次变更时间
     *
     * 仅在状态发生实际变化时写入，用于判断员工在历史考勤日是否处于有效状态。
     * 为空表示创建后从未变更过状态。
     */
    @Column(name = "status_changed_at")
    var statusChangedAt: LocalDateTime? = null,

    /**
     * 所属部门
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id", nullable = false)
    var department: DepartmentEntity? = null

) : BaseEntity()
