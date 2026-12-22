package com.eggetteluo.oasystem.attendance.job

import com.eggetteluo.oasystem.attendance.service.AttendanceSettlementService
import com.eggetteluo.oasystem.user.enums.UserStatus
import com.eggetteluo.oasystem.user.repository.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.data.domain.PageRequest
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.DayOfWeek
import java.time.LocalDate

@Component
class AttendanceSettlementJob(
    private val userRepository: UserRepository,
    private val attendanceSettlementService: AttendanceSettlementService
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    companion object {
        private const val BATCH_SIZE = 200
    }

    /**
     * 每天凌晨 00:05 结算前一天的考勤
     */
    @Scheduled(
        cron = "\${app.attendance.settlement-cron:0 5 0 * * *}"
    )
    fun settleYesterday() {
        // 计算需要结算的日期
        val attendanceDate = LocalDate.now().minusDays(1)

        // 跳过周末
        if (!isWorkingDay(attendanceDate)) {
            logger.info("日期 {} 不是工作日，跳过考勤结算", attendanceDate)
            return
        }

        logger.info("开始结算 {} 的员工考勤", attendanceDate)

        var pageNumber = 0

        var totalCreated = 0
        var totalUpdated = 0
        var totalUnchanged = 0

        // 只统计在考勤日期结束前已经创建的员工
        val createdAtBefore = attendanceDate.plusDays(1)
            .atStartOfDay()

        // 考勤日当天的开始时间，用于判断状态变更/删除是否发生在考勤日及之后
        val dayStart = attendanceDate.atStartOfDay()

        while (true) {
            // 分页查询结算候选人
            val userPage = userRepository.findSettlementCandidates(
                activeStatus = UserStatus.ACTIVE,
                createdAtBefore = createdAtBefore,
                dayStart = dayStart,
                pageable = PageRequest.of(pageNumber, BATCH_SIZE)
            )

            if (userPage.isEmpty) {
                break
            }

            // 提取用户Id
            val userIds = userPage.content.mapNotNull { it.id }

            // 结算当前批次
            val result = attendanceSettlementService.settleBatch(
                attendanceDate = attendanceDate,
                userIds = userIds
            )

            totalCreated += result.createdCount
            totalUpdated += result.updatedCount
            totalUnchanged += result.unchangedCount

            pageNumber++

            if (!userPage.hasNext()) {
                break
            }
        }

        logger.info(
            "考勤结算完成：日期={}, 新增={}, 更新={}, 无需修改={}",
            attendanceDate,
            totalCreated,
            totalUpdated,
            totalUnchanged
        )
    }

    /**
     * 判断是否为工作日
     */
    private fun isWorkingDay(date: LocalDate): Boolean {
        return date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
    }

}