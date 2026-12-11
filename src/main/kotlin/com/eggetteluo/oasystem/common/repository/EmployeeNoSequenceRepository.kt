package com.eggetteluo.oasystem.common.repository

import com.eggetteluo.oasystem.common.entity.EmployeeNoSequenceEntity
import io.lettuce.core.dynamic.annotation.Param
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query

/**
 * 工号序列仓储
 */
interface EmployeeNoSequenceRepository : JpaRepository<EmployeeNoSequenceEntity, Int> {

    /**
     * 查询指定年份的工号序列并加写锁
     *
     * 使用悲观写锁，同一时刻只允许一个事务推进序号，避免并发生成重复工号。
     *
     * @param year 年份
     * @return 该年份的序列记录，未初始化时返回 null
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM EmployeeNoSequenceEntity s WHERE s.year = :year")
    fun findByYearForUpdate(@Param("year") year: Int): EmployeeNoSequenceEntity?

}