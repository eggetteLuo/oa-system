package com.eggetteluo.oasystem.attendance.service

import com.eggetteluo.oasystem.attendance.config.AttendanceProperties
import com.eggetteluo.oasystem.attendance.enums.CheckInStatus
import com.eggetteluo.oasystem.attendance.enums.CheckOutStatus
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.LocalTime

/**
 * 考勤状态计算器
 *
 * 统一计算上下班打卡对应的考勤状态和迟到/早退分钟数，
 * 供打卡接口与 HR 手动调整接口共用，保证判定规则一致。
 */
@Component
class AttendanceStatusCalculator(
    private val attendanceProperties: AttendanceProperties
) {

    /**
     * 计算上班考勤状态
     */
    fun calculateCheckInStatus(
        checkInTime: LocalTime
    ): Pair<CheckInStatus, Int> {
        val deadline = attendanceProperties.workStart
            .plusMinutes(attendanceProperties.lateGraceMinutes)

        // 宽限时间内打卡，视为正常
        if (!checkInTime.isAfter(deadline)) {
            return CheckInStatus.NORMAL to 0
        }

        // 超过宽限时间，视为迟到
        val lateMinutes = calculateMinutesCeil(
            attendanceProperties.workStart,
            checkInTime
        )

        return CheckInStatus.LATE to lateMinutes
    }

    /**
     * 计算下班考勤状态
     */
    fun calculateCheckOutStatus(
        checkOutTime: LocalTime
    ): Pair<CheckOutStatus, Int> {
        // 达到规定下班时间，视为正常
        if (!checkOutTime.isBefore(attendanceProperties.workEnd)) {
            return CheckOutStatus.NORMAL to 0
        }

        // 早于规定下班时间，视为早退
        val earlyLeaveMinutes = calculateMinutesCeil(
            checkOutTime,
            attendanceProperties.workEnd
        )

        return CheckOutStatus.EARLY_LEAVE to earlyLeaveMinutes
    }

    /**
     * 将时间差向上取整为分钟
     *
     * 例如：
     * 1 秒 -> 1 分钟
     * 60 秒 -> 1 分钟
     * 61 秒 -> 2 分钟
     */
    private fun calculateMinutesCeil(
        start: LocalTime,
        end: LocalTime
    ): Int {
        val seconds = Duration.between(start, end).seconds

        return ((seconds + 59) / 60)
            .toInt()
            .coerceAtLeast(0)
    }
}
