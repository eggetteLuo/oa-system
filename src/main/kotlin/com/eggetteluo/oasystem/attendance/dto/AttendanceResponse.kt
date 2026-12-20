package com.eggetteluo.oasystem.attendance.dto

import com.eggetteluo.oasystem.attendance.enums.CheckInStatus
import com.eggetteluo.oasystem.attendance.enums.CheckOutStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

data class AttendanceResponse(
    val id: UUID,
    val userId: UUID,
    val attendanceDate: LocalDate,
    val checkInAt: LocalDateTime?,
    val checkOutAt: LocalDateTime?,
    val checkInStatus: CheckInStatus?,
    val checkOutStatus: CheckOutStatus?,
    val lateMinutes: Int,
    val earlyLeaveMinutes: Int
)