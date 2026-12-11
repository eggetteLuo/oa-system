package com.eggetteluo.oasystem.common.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table

/**
 * 工号序列表实体
 *
 * 对应 employee_no_sequence 表，每年一行，记录该年度已发放到的序号。
 * 生成工号时对该行加悲观锁，避免并发下产生重复工号。
 */
@Entity
@Table(name = "employee_no_sequence")
class EmployeeNoSequenceEntity(

    /**
     * 年份，同时也是主键
     */
    @Id
    @Column(nullable = false)
    var year: Int,

    /**
     * 当前已发放到的序号
     *
     * 从 0 开始，每次生成工号时加一。
     */
    @Column(nullable = false)
    var currentValue: Long = 0

)
