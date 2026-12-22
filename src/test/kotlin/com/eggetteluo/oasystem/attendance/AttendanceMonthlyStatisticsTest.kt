package com.eggetteluo.oasystem.attendance

import com.eggetteluo.oasystem.attendance.entity.AttendanceRecordEntity
import com.eggetteluo.oasystem.attendance.enums.CheckInStatus
import com.eggetteluo.oasystem.attendance.enums.CheckOutStatus
import com.eggetteluo.oasystem.attendance.repository.AttendanceRepository
import com.eggetteluo.oasystem.attendance.service.AttendanceService
import com.eggetteluo.oasystem.common.exception.BusinessException
import com.eggetteluo.oasystem.department.repository.DepartmentRepository
import com.eggetteluo.oasystem.user.entity.UserEntity
import com.eggetteluo.oasystem.user.repository.UserRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * 月度考勤统计测试
 */
@SpringBootTest
@Transactional
class AttendanceMonthlyStatisticsTest {

    @Autowired
    private lateinit var attendanceService: AttendanceService

    @Autowired
    private lateinit var attendanceRepository: AttendanceRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var departmentRepository: DepartmentRepository

    /**
     * 合法月份应返回正确统计，且只统计当月记录
     */
    @Test
    fun validMonthReturnsCorrectStatistics() {
        val userId = createUser()

        attendanceRepository.saveAllAndFlush(
            listOf(
                // 上月记录，不应计入 12 月统计
                AttendanceRecordEntity(
                    userId = userId,
                    attendanceDate = LocalDate.of(2026, 11, 30),
                    checkInAt = LocalDateTime.of(2026, 11, 30, 9, 0),
                    checkOutAt = LocalDateTime.of(2026, 11, 30, 18, 0),
                    checkInStatus = CheckInStatus.NORMAL,
                    checkOutStatus = CheckOutStatus.NORMAL
                ),
                // 正常上下班
                AttendanceRecordEntity(
                    userId = userId,
                    attendanceDate = LocalDate.of(2026, 12, 21),
                    checkInAt = LocalDateTime.of(2026, 12, 21, 9, 0),
                    checkOutAt = LocalDateTime.of(2026, 12, 21, 18, 0),
                    checkInStatus = CheckInStatus.NORMAL,
                    checkOutStatus = CheckOutStatus.NORMAL
                ),
                // 迟到且下班缺卡
                AttendanceRecordEntity(
                    userId = userId,
                    attendanceDate = LocalDate.of(2026, 12, 22),
                    checkInAt = LocalDateTime.of(2026, 12, 22, 9, 20),
                    checkOutAt = null,
                    checkInStatus = CheckInStatus.LATE,
                    checkOutStatus = CheckOutStatus.MISSING,
                    lateMinutes = 20
                )
            )
        )

        val result = attendanceService.getUserMonthlyStatistics(
            userId = userId,
            year = 2026,
            month = 12
        )

        assertEquals(userId, result.userId)
        assertEquals(2026, result.year)
        assertEquals(12, result.month)
        assertEquals(2, result.recordedDays)
        assertEquals(2, result.attendanceDays)
        assertEquals(1, result.normalAttendanceDays)
        assertEquals(1, result.lateDays)
        assertEquals(0, result.earlyLeaveDays)
        assertEquals(0, result.missingCheckInDays)
        assertEquals(1, result.missingCheckOutDays)
        assertEquals(20, result.totalLateMinutes)
        assertEquals(0, result.totalEarlyLeaveMinutes)
    }

    /**
     * 非法月份应抛出业务异常
     */
    @Test
    fun invalidMonthThrowsBusinessException() {
        val userId = createUser()

        listOf(0, 13).forEach { month ->
            val exception = assertFailsWith<BusinessException> {
                attendanceService.getUserMonthlyStatistics(
                    userId = userId,
                    year = 2026,
                    month = month
                )
            }
            assertEquals(400, exception.code)
            assertEquals("月份必须在 1 到 12 之间", exception.message)
        }
    }

    /**
     * 非法年份应抛出业务异常
     */
    @Test
    fun invalidYearThrowsBusinessException() {
        val userId = createUser()

        val exception = assertFailsWith<BusinessException> {
            attendanceService.getUserMonthlyStatistics(
                userId = userId,
                year = Int.MAX_VALUE,
                month = 12
            )
        }
        assertEquals(400, exception.code)
        assertEquals("年份不合法", exception.message)
    }

    /**
     * 创建测试用户
     */
    private fun createUser(): UUID {
        val suffix = UUID.randomUUID().toString().take(8)
        val department = departmentRepository.findAll().first()

        val user = userRepository.saveAndFlush(
            UserEntity(
                employeeNo = "T$suffix",
                username = "test-$suffix",
                password = "test-password",
                realName = "测试员工",
                department = department
            )
        )

        return requireNotNull(user.id)
    }

}
