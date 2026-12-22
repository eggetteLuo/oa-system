package com.eggetteluo.oasystem.attendance.service

import com.eggetteluo.oasystem.attendance.dto.AttendanceSettlementResult
import com.eggetteluo.oasystem.attendance.entity.AttendanceRecordEntity
import com.eggetteluo.oasystem.attendance.enums.CheckInStatus
import com.eggetteluo.oasystem.attendance.enums.CheckOutStatus
import com.eggetteluo.oasystem.attendance.repository.AttendanceRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.util.UUID

@Service
class AttendanceSettlementService(
    private val attendanceRepository: AttendanceRepository
) {

    /**
     * 结算指定员工在指定日期的考勤
     *
     * 每批员工独立开启事务，避免一次结算大量员工时事务过大
     */
    @Transactional
    fun settleBatch(
        attendanceDate: LocalDate,
        userIds: Collection<UUID>,
    ): AttendanceSettlementResult {
        val uniqueUserIds = userIds.toSet()

        if (uniqueUserIds.isEmpty()) {
            return AttendanceSettlementResult(0, 0, 0)
        }

        // 批量查询当天已存在的考勤记录
        val existingRecords = attendanceRepository.findAllByUserIdInAndAttendanceDateAndDeletedAtIsNull(
            userIds = uniqueUserIds,
            attendanceDate = attendanceDate
        )

        // 根据 userId 建立索引
        val recordMap = existingRecords.associateBy { it.userId }

        val recordsToSave = mutableListOf<AttendanceRecordEntity>()

        var createdCount = 0
        var updatedCount = 0
        var unchangedCount = 0

        for (userId in uniqueUserIds) {
            val record = recordMap[userId]

            // 完全没有打卡记录，新增上下班均缺卡的记录
            if (record == null) {
                val missingRecord = AttendanceRecordEntity(
                    userId = userId,
                    attendanceDate = attendanceDate,
                    checkInStatus = CheckInStatus.MISSING,
                    checkOutStatus = CheckOutStatus.MISSING
                )
                recordsToSave.add(missingRecord)
                createdCount++
                continue
            }

            // 已有打卡记录，修正上下班缺卡状态
            if (normalizeMissingStatuses(record)) {
                recordsToSave.add(record)
                updatedCount++
            } else {
                unchangedCount++
            }
        }

        // 只保存新增或发生变化的记录
        if (recordsToSave.isNotEmpty()) {
            attendanceRepository.saveAllAndFlush(recordsToSave)
        }

        return AttendanceSettlementResult(
            createdCount = createdCount,
            updatedCount = updatedCount,
            unchangedCount = unchangedCount
        )
    }

    /**
     * 根据打卡时间推导应有状态，并将缺少打卡的一侧修正为缺卡
     *
     * @return 状态是否发生变化
     */
    private fun normalizeMissingStatuses(record: AttendanceRecordEntity): Boolean {
        val expectedCheckInStatus =
            if (record.checkInAt == null) CheckInStatus.MISSING else record.checkInStatus

        val expectedCheckOutStatus =
            if (record.checkOutAt == null) CheckOutStatus.MISSING else record.checkOutStatus

        val changed = expectedCheckInStatus != record.checkInStatus ||
            expectedCheckOutStatus != record.checkOutStatus

        record.checkInStatus = expectedCheckInStatus
        record.checkOutStatus = expectedCheckOutStatus

        return changed
    }

}