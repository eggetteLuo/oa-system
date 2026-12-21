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

        // 批量查询当天已存在的聊天记录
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

        uniqueUserIds.forEach { userId ->
            val record = recordMap[userId]
            when {
                // 情况一：完全没有打卡记录
                record == null -> {
                    val missingRecord = AttendanceRecordEntity(
                        userId = userId,
                        attendanceDate = attendanceDate,
                        checkInStatus = CheckInStatus.MISSING,
                        checkOutStatus = CheckOutStatus.MISSING
                    )
                    recordsToSave.add(missingRecord)
                    createdCount++
                }

                // 情况二：没有打上班卡
                record.checkInAt == null -> {
                    if (record.checkInStatus != CheckInStatus.MISSING) {
                        record.checkInStatus = CheckInStatus.MISSING
                        recordsToSave.add(record)
                        updatedCount++
                    } else {
                        unchangedCount++
                    }
                }

                // 情况三：没有打下班卡
                record.checkOutAt == null -> {
                    if (record.checkOutStatus != CheckOutStatus.MISSING) {
                        record.checkOutStatus = CheckOutStatus.MISSING
                        recordsToSave.add(record)
                        updatedCount++
                    } else {
                        unchangedCount++
                    }
                }

                // 情况四：上下班打卡均完成
                else -> {
                    unchangedCount++
                }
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

}