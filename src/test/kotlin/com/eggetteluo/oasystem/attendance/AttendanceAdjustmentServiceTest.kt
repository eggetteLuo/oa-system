package com.eggetteluo.oasystem.attendance

import com.eggetteluo.oasystem.attendance.dto.AdjustAttendanceRequest
import com.eggetteluo.oasystem.attendance.entity.AttendanceRecordEntity
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentScope
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentSource
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentStatus
import com.eggetteluo.oasystem.attendance.enums.CheckInStatus
import com.eggetteluo.oasystem.attendance.enums.CheckOutStatus
import com.eggetteluo.oasystem.attendance.repository.AttendanceAdjustmentRepository
import com.eggetteluo.oasystem.attendance.repository.AttendanceRepository
import com.eggetteluo.oasystem.attendance.service.AttendanceAdjustmentService
import com.eggetteluo.oasystem.auth.principal.LoginUserPrincipal
import com.eggetteluo.oasystem.common.exception.BusinessException
import com.eggetteluo.oasystem.department.repository.DepartmentRepository
import com.eggetteluo.oasystem.user.entity.UserEntity
import com.eggetteluo.oasystem.user.repository.UserRepository
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * HR 手动修改考勤测试
 */
@SpringBootTest
@Transactional
class AttendanceAdjustmentServiceTest {

    @Autowired
    private lateinit var attendanceAdjustmentService: AttendanceAdjustmentService

    @Autowired
    private lateinit var attendanceRepository: AttendanceRepository

    @Autowired
    private lateinit var attendanceAdjustmentRepository: AttendanceAdjustmentRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var departmentRepository: DepartmentRepository

    @AfterEach
    fun clearSecurityContext() {
        SecurityContextHolder.clearContext()
    }

    /**
     * 无考勤记录时，同时调整上下班应新建记录并立即生效
     */
    @Test
    fun hrAdjustBothCreatesRecordAndApprovedAdjustment() {
        val operatorId = loginAsHr()
        val userId = createUser()
        val date = LocalDate.of(2026, 12, 21) // 周一，历史工作日

        val response = attendanceAdjustmentService.hrAdjust(
            userId = userId,
            request = AdjustAttendanceRequest(
                attendanceDate = date,
                adjustmentScope = AttendanceAdjustmentScope.BOTH,
                checkInAt = LocalDateTime.of(2026, 12, 21, 9, 10),
                checkOutAt = LocalDateTime.of(2026, 12, 21, 18, 0),
                reason = "补录考勤"
            )
        )

        assertEquals(AttendanceAdjustmentSource.HR_MANUAL, response.source)
        assertEquals(AttendanceAdjustmentStatus.APPROVED, response.status)
        assertEquals(operatorId, response.initiatorId)
        assertEquals(operatorId, response.handledBy)
        assertNotNull(response.handledAt)
        assertNotNull(response.attendanceRecordId)
        assertNull(response.beforeCheckInAt)
        assertNull(response.beforeCheckOutAt)
        assertEquals(LocalDateTime.of(2026, 12, 21, 9, 10), response.afterCheckInAt)
        assertEquals(LocalDateTime.of(2026, 12, 21, 18, 0), response.afterCheckOutAt)

        val record = attendanceRepository.findByUserIdAndAttendanceDateAndDeletedAtIsNull(userId, date)
        assertNotNull(record)
        assertEquals(LocalDateTime.of(2026, 12, 21, 9, 10), record.checkInAt)
        assertEquals(CheckInStatus.LATE, record.checkInStatus)
        assertEquals(10, record.lateMinutes)
        assertEquals(CheckOutStatus.NORMAL, record.checkOutStatus)
        assertEquals(0, record.earlyLeaveMinutes)

        val adjustments = attendanceAdjustmentRepository
            .findAllByUserIdAndAttendanceDateAndDeletedAtIsNullOrderByCreatedAtDesc(userId, date)
        assertEquals(1, adjustments.size)
        assertEquals(record.id, adjustments.first().attendanceRecordId)
    }

    /**
     * 仅调整上班时，应保留原有下班记录，并记录调整前后快照
     */
    @Test
    fun hrAdjustCheckInOnlyKeepsCheckOutAndRecordsBeforeSnapshot() {
        loginAsHr()
        val userId = createUser()
        val date = LocalDate.of(2026, 12, 22)

        val existing = AttendanceRecordEntity(
            userId = userId,
            attendanceDate = date,
            checkInAt = LocalDateTime.of(2026, 12, 22, 9, 30),
            checkOutAt = LocalDateTime.of(2026, 12, 22, 17, 30),
            checkInStatus = CheckInStatus.LATE,
            checkOutStatus = CheckOutStatus.EARLY_LEAVE,
            lateMinutes = 30,
            earlyLeaveMinutes = 30
        )
        attendanceRepository.saveAndFlush(existing)

        val response = attendanceAdjustmentService.hrAdjust(
            userId = userId,
            request = AdjustAttendanceRequest(
                attendanceDate = date,
                adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                checkInAt = LocalDateTime.of(2026, 12, 22, 9, 0),
                reason = "实际按时到岗"
            )
        )

        assertEquals(LocalDateTime.of(2026, 12, 22, 9, 30), response.beforeCheckInAt)
        assertEquals(LocalDateTime.of(2026, 12, 22, 17, 30), response.beforeCheckOutAt)
        assertEquals(LocalDateTime.of(2026, 12, 22, 9, 0), response.afterCheckInAt)
        assertEquals(LocalDateTime.of(2026, 12, 22, 17, 30), response.afterCheckOutAt)

        val updated = attendanceRepository.findByUserIdAndAttendanceDateAndDeletedAtIsNull(userId, date)
        assertNotNull(updated)
        assertEquals(CheckInStatus.NORMAL, updated.checkInStatus)
        assertEquals(0, updated.lateMinutes)
        assertEquals(CheckOutStatus.EARLY_LEAVE, updated.checkOutStatus)
        assertEquals(30, updated.earlyLeaveMinutes)
    }

    /**
     * 历史日期仅补录上班时，新建记录的下班侧应标记为缺卡
     */
    @Test
    fun hrAdjustCheckInOnPastDateMarksMissingCheckOut() {
        loginAsHr()
        val userId = createUser()
        val date = LocalDate.of(2026, 12, 23)

        attendanceAdjustmentService.hrAdjust(
            userId = userId,
            request = AdjustAttendanceRequest(
                attendanceDate = date,
                adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                checkInAt = LocalDateTime.of(2026, 12, 23, 9, 0),
                reason = "补录上班打卡"
            )
        )

        val record = attendanceRepository.findByUserIdAndAttendanceDateAndDeletedAtIsNull(userId, date)
        assertNotNull(record)
        assertEquals(CheckInStatus.NORMAL, record.checkInStatus)
        assertEquals(CheckOutStatus.MISSING, record.checkOutStatus)
        assertNull(record.checkOutAt)
    }

    /**
     * 非法参数应被拒绝
     */
    @Test
    fun hrAdjustRejectsInvalidRequests() {
        loginAsHr()
        val userId = createUser()

        // 未来日期
        assertFailsWith<BusinessException> {
            attendanceAdjustmentService.hrAdjust(
                userId,
                AdjustAttendanceRequest(
                    attendanceDate = LocalDate.now().plusDays(1),
                    adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                    checkInAt = LocalDate.now().plusDays(1).atTime(9, 0),
                    reason = "未来日期"
                )
            )
        }

        // 周末
        assertFailsWith<BusinessException> {
            attendanceAdjustmentService.hrAdjust(
                userId,
                AdjustAttendanceRequest(
                    attendanceDate = LocalDate.of(2026, 12, 20), // 周日
                    adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                    checkInAt = LocalDateTime.of(2026, 12, 20, 9, 0),
                    reason = "周末"
                )
            )
        }

        // 下班早于上班
        assertFailsWith<BusinessException> {
            attendanceAdjustmentService.hrAdjust(
                userId,
                AdjustAttendanceRequest(
                    attendanceDate = LocalDate.of(2026, 12, 21),
                    adjustmentScope = AttendanceAdjustmentScope.BOTH,
                    checkInAt = LocalDateTime.of(2026, 12, 21, 18, 0),
                    checkOutAt = LocalDateTime.of(2026, 12, 21, 9, 0),
                    reason = "时间顺序错误"
                )
            )
        }

        // 调整范围与传入时间不匹配
        assertFailsWith<BusinessException> {
            attendanceAdjustmentService.hrAdjust(
                userId,
                AdjustAttendanceRequest(
                    attendanceDate = LocalDate.of(2026, 12, 21),
                    adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                    checkInAt = LocalDateTime.of(2026, 12, 21, 9, 0),
                    checkOutAt = LocalDateTime.of(2026, 12, 21, 18, 0),
                    reason = "范围不匹配"
                )
            )
        }
    }

    /**
     * 模拟当前登录 HR
     */
    private fun loginAsHr(): UUID {
        val operatorId = UUID.randomUUID()
        val principal = LoginUserPrincipal(operatorId, "hr-test")
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(principal, null, emptyList())
        return operatorId
    }

    /**
     * 创建测试员工
     */
    private fun createUser(): UUID {
        val suffix = UUID.randomUUID().toString().take(8)
        val department = departmentRepository.findAll().first()

        val user = UserEntity(
            employeeNo = "A$suffix",
            username = "adjust-$suffix",
            password = "test-password",
            realName = "被调整员工",
            department = department
        )

        return requireNotNull(userRepository.saveAndFlush(user).id)
    }

}
