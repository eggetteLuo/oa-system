package com.eggetteluo.oasystem.attendance.dto

/**
 * 每日考勤结算结果
 */
data class AttendanceSettlementResult(
    val createdCount: Int,
    val updatedCount: Int,
    val unchangedCount: Int
)
