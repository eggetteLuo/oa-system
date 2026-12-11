package com.eggetteluo.oasystem.common.service

import com.eggetteluo.oasystem.common.entity.EmployeeNoSequenceEntity
import com.eggetteluo.oasystem.common.exception.BusinessException
import com.eggetteluo.oasystem.common.repository.EmployeeNoSequenceRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 工号服务
 *
 * 工号格式为 EMP + 年份 + 四位序号，按年度独立计数，
 * 每年首次使用时由 initializeYear 建立当年序列记录。
 */
@Service
class EmployeeNoService(
    private val employeeNoSequenceRepository: EmployeeNoSequenceRepository
) {

    /**
     * 初始化指定年份的工号序列
     *
     * 已存在则跳过，重复调用是安全的。
     *
     * @param year 年份
     */
    @Transactional
    fun initializeYear(year: Int) {
        if (!employeeNoSequenceRepository.existsById(year)) {
            employeeNoSequenceRepository.saveAndFlush(
                EmployeeNoSequenceEntity(
                    year = year,
                    currentValue = 0
                )
            )
        }
    }

    /**
     * 生成工号
     *
     * 对当年序列行加悲观锁后自增，保证并发安全；年度序号上限为 9999。
     *
     * @return 形如 EMP20260001 的工号
     */
    @Transactional
    fun generateEmployeeNo(): String {
        val year = LocalDateTime.now().year
        val sequence = employeeNoSequenceRepository.findByYearForUpdate(year)
            ?: throw BusinessException(500, "$year 年的工号尚未初始化")
        val nextValue = sequence.currentValue + 1
        if (nextValue > 9999) {
            throw BusinessException(500, "$year 年的工号已达到上限")
        }
        sequence.currentValue = nextValue
        return "EMP$year${nextValue.toString().padStart(4, '0')}"
    }

}