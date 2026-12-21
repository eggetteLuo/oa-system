package com.eggetteluo.oasystem.attendance.job

import com.eggetteluo.oasystem.attendance.service.AttendanceSettlementService
import com.eggetteluo.oasystem.user.enums.UserStatus
import com.eggetteluo.oasystem.user.repository.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.data.domain.PageRequest
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate

@Component
class AttendanceSettlementJob(
    private val userRepository: UserRepository,
    private val attendanceSettlementService: AttendanceSettlementService,
    @Qualifier("attendanceClock")
    private val clock: Clock
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    companion object {
        private const val BATCH_SIZE = 200
    }

    /**
     * 每天凌晨 00:05 结算前一天的考勤
     */
    @Scheduled(
        cron = "\${oa.attendance.settlement-cron:0 5 0 * * *}",
        zone = "\${oa.attendance.zone-id:Asia/Singapore}"
    )
    fun settleYesterday() {
        // 计算需要结算的日期
        val attendanceDate = LocalDate.now(clock).minusDays(1)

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

        while (true) {
            // 分页查询有效员工
            val userPage = userRepository.findAllByStatusAndDeletedAtIsNullAndCreatedAtLessThanOrderByIdAsc(
                status = UserStatus.ACTIVE,
                createdAt = createdAtBefore,
                pageable = PageRequest.of(pageNumber, 10)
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