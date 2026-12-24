package com.eggetteluo.oasystem.attendance

import com.eggetteluo.oasystem.attendance.dto.AdjustAttendanceRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceAdjustmentQueryRequest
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
import jakarta.validation.Validator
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
import kotlin.test.assertTrue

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

    @Autowired
    private lateinit var validator: Validator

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

        // 调整时间晚于当前时间
        assertFailsWith<BusinessException> {
            attendanceAdjustmentService.hrAdjust(
                userId,
                AdjustAttendanceRequest(
                    attendanceDate = LocalDate.now(),
                    adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                    checkInAt = LocalDate.now().atTime(23, 59, 59),
                    reason = "未来时间"
                )
            )
        }
    }

    /**
     * 查询调整记录详情：存在时返回完整信息，不存在或已软删除按 404 处理
     */
    @Test
    fun getAdjustmentDetailReturnsRecordAndHidesDeleted() {
        loginAsHr()
        val userId = createUser()

        val created = attendanceAdjustmentService.hrAdjust(
            userId = userId,
            request = AdjustAttendanceRequest(
                attendanceDate = LocalDate.of(2026, 12, 21),
                adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                checkInAt = LocalDateTime.of(2026, 12, 21, 9, 0),
                reason = "详情测试"
            )
        )

        val detail = attendanceAdjustmentService.getAdjustmentDetail(created.id)
        assertEquals(created.id, detail.id)
        assertEquals(userId, detail.userId)
        assertEquals(LocalDate.of(2026, 12, 21), detail.attendanceDate)
        assertEquals(AttendanceAdjustmentScope.CHECK_IN, detail.adjustmentScope)
        assertEquals(AttendanceAdjustmentSource.HR_MANUAL, detail.source)
        assertEquals(AttendanceAdjustmentStatus.APPROVED, detail.status)
        assertEquals("详情测试", detail.reason)
        assertEquals(created.afterCheckInAt, detail.afterCheckInAt)
        assertNotNull(detail.handledAt)

        // 不存在的记录
        val missing = assertFailsWith<BusinessException> {
            attendanceAdjustmentService.getAdjustmentDetail(UUID.randomUUID())
        }
        assertEquals(404, missing.code)
        assertEquals("调整记录不存在", missing.message)

        // 软删除后按不存在处理
        val entity = attendanceAdjustmentRepository.findById(created.id).orElseThrow()
        entity.deletedAt = LocalDateTime.now()
        attendanceAdjustmentRepository.saveAndFlush(entity)

        val deleted = assertFailsWith<BusinessException> {
            attendanceAdjustmentService.getAdjustmentDetail(created.id)
        }
        assertEquals(404, deleted.code)
        assertEquals("调整记录不存在", deleted.message)
    }

    /**
     * 考勤调整记录应支持不加员工筛选查询全部，并支持多条件筛选与分页
     */
    @Test
    fun searchAdjustmentsSupportsAllFiltersAndPaging() {
        // 第一位 HR 调整员工 A 两次
        loginAsHr()
        val userA = createUser()
        val first = attendanceAdjustmentService.hrAdjust(
            userId = userA,
            request = AdjustAttendanceRequest(
                attendanceDate = LocalDate.of(2026, 12, 21),
                adjustmentScope = AttendanceAdjustmentScope.BOTH,
                checkInAt = LocalDateTime.of(2026, 12, 21, 9, 0),
                checkOutAt = LocalDateTime.of(2026, 12, 21, 18, 0),
                reason = "第一次调整"
            )
        )
        val second = attendanceAdjustmentService.hrAdjust(
            userId = userA,
            request = AdjustAttendanceRequest(
                attendanceDate = LocalDate.of(2026, 12, 22),
                adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                checkInAt = LocalDateTime.of(2026, 12, 22, 9, 10),
                reason = "第二次调整"
            )
        )

        // 第二位 HR 调整员工 B 一次
        val operator2 = loginAsHr()
        val userB = createUser()
        val third = attendanceAdjustmentService.hrAdjust(
            userId = userB,
            request = AdjustAttendanceRequest(
                attendanceDate = LocalDate.of(2026, 12, 23),
                adjustmentScope = AttendanceAdjustmentScope.CHECK_OUT,
                checkOutAt = LocalDateTime.of(2026, 12, 23, 18, 0),
                reason = "第三次调整"
            )
        )

        // 不加任何筛选条件时查询全部记录
        val all = searchAdjustments(size = 100)
        assertTrue(all.totalElements >= 3)
        val allIds = all.content.map { it.id }.toSet()
        assertTrue(allIds.containsAll(listOf(first.id, second.id, third.id)))

        // 按员工筛选后分页
        val page0 = searchAdjustments(userId = userA, page = 0, size = 1)
        assertEquals(2, page0.totalElements)
        assertEquals(2, page0.totalPages)
        assertEquals(1, page0.content.size)
        assertEquals(1, page0.numberOfElements)

        val page1 = searchAdjustments(userId = userA, page = 1, size = 1)
        assertEquals(1, page1.content.size)
        assertEquals(
            setOf(first.id, second.id),
            setOf(page0.content.first().id, page1.content.first().id)
        )

        // 按处理人筛选
        val byHandler = searchAdjustments(handledBy = operator2, size = 10)
        assertEquals(1, byHandler.totalElements)
        assertEquals(third.id, byHandler.content.first().id)
        assertEquals(operator2, byHandler.content.first().handledBy)

        // 按调整范围筛选
        val byScope = searchAdjustments(userId = userB, adjustmentScope = AttendanceAdjustmentScope.CHECK_OUT)
        assertEquals(1, byScope.totalElements)
        assertEquals(third.id, byScope.content.first().id)

        // 按调整来源筛选
        val bySource = searchAdjustments(userId = userA, source = AttendanceAdjustmentSource.HR_MANUAL)
        assertEquals(2, bySource.totalElements)
        assertTrue(bySource.content.all { it.source == AttendanceAdjustmentSource.HR_MANUAL })

        val byEmployeeRequest = searchAdjustments(userId = userA, source = AttendanceAdjustmentSource.EMPLOYEE_REQUEST)
        assertEquals(0, byEmployeeRequest.totalElements)

        // 按处理状态筛选
        val approved = searchAdjustments(userId = userA, status = AttendanceAdjustmentStatus.APPROVED)
        assertEquals(2, approved.totalElements)

        val pending = searchAdjustments(userId = userA, status = AttendanceAdjustmentStatus.PENDING)
        assertEquals(0, pending.totalElements)

        // 按考勤日期范围筛选（支持只传开始日期或只传结束日期）
        val byDate = searchAdjustments(
            userId = userA,
            startDate = LocalDate.of(2026, 12, 22),
            endDate = LocalDate.of(2026, 12, 22)
        )
        assertEquals(1, byDate.totalElements)
        assertEquals(second.id, byDate.content.first().id)
        assertEquals(LocalDate.of(2026, 12, 22), byDate.content.first().attendanceDate)

        val fromDate = searchAdjustments(
            userId = userA,
            startDate = LocalDate.of(2026, 12, 22)
        )
        assertEquals(1, fromDate.totalElements)
        assertEquals(second.id, fromDate.content.first().id)

        val untilDate = searchAdjustments(
            userId = userA,
            endDate = LocalDate.of(2026, 12, 21)
        )
        assertEquals(1, untilDate.totalElements)
        assertEquals(first.id, untilDate.content.first().id)

        // 按记录创建时间范围筛选
        val now = LocalDateTime.now()
        val byCreatedTime = searchAdjustments(
            userId = userA,
            createdAtStart = now.minusMinutes(10),
            createdAtEnd = now.plusMinutes(1)
        )
        assertEquals(2, byCreatedTime.totalElements)

        val futureTime = searchAdjustments(
            userId = userA,
            createdAtStart = now.plusDays(1)
        )
        assertEquals(0, futureTime.totalElements)
    }

    /**
     * 查询 DTO 的分页参数校验注解应生效
     */
    @Test
    fun queryRequestValidationRejectsInvalidPaging() {
        val invalidPage = validator.validate(AttendanceAdjustmentQueryRequest(page = -1))
        assertEquals(1, invalidPage.size)
        assertEquals("页码不能小于 0", invalidPage.first().message)

        val invalidMinSize = validator.validate(AttendanceAdjustmentQueryRequest(size = 0))
        assertEquals(1, invalidMinSize.size)
        assertEquals("每页记录数不能小于 1", invalidMinSize.first().message)

        val invalidMaxSize = validator.validate(AttendanceAdjustmentQueryRequest(size = 101))
        assertEquals(1, invalidMaxSize.size)
        assertEquals("每页记录数不能超过 100", invalidMaxSize.first().message)

        val invalidDateRange = validator.validate(
            AttendanceAdjustmentQueryRequest(
                startDate = LocalDate.of(2026, 12, 23),
                endDate = LocalDate.of(2026, 12, 22)
            )
        )
        assertEquals(1, invalidDateRange.size)
        assertEquals("开始日期不能晚于结束日期", invalidDateRange.first().message)

        val invalidCreatedAtRange = validator.validate(
            AttendanceAdjustmentQueryRequest(
                createdAtStart = LocalDateTime.of(2026, 12, 24, 12, 0),
                createdAtEnd = LocalDateTime.of(2026, 12, 24, 10, 0)
            )
        )
        assertEquals(1, invalidCreatedAtRange.size)
        assertEquals("创建开始时间不能晚于结束时间", invalidCreatedAtRange.first().message)

        assertTrue(validator.validate(AttendanceAdjustmentQueryRequest()).isEmpty())
    }

    /**
     * 调整请求的结构性校验由 DTO 上的校验注解完成
     */
    @Test
    fun adjustRequestValidationRejectsInvalidCombinations() {
        val date = LocalDate.of(2026, 12, 21)

        // 仅调整上班但未提供上班时间
        val checkInMissing = validator.validate(
            AdjustAttendanceRequest(
                attendanceDate = date,
                adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                reason = "缺少上班时间"
            )
        )
        assertEquals(1, checkInMissing.size)
        assertEquals(
            "调整上班打卡时必须提供上班时间，且不能提供下班时间",
            checkInMissing.first().message
        )

        // 仅调整上班却提供了下班时间
        val checkInWithExtraCheckOut = validator.validate(
            AdjustAttendanceRequest(
                attendanceDate = date,
                adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                checkInAt = date.atTime(9, 0),
                checkOutAt = date.atTime(18, 0),
                reason = "多余下班时间"
            )
        )
        assertEquals(1, checkInWithExtraCheckOut.size)
        assertEquals(
            "调整上班打卡时必须提供上班时间，且不能提供下班时间",
            checkInWithExtraCheckOut.first().message
        )

        // 仅调整下班但未提供下班时间
        val checkOutMissing = validator.validate(
            AdjustAttendanceRequest(
                attendanceDate = date,
                adjustmentScope = AttendanceAdjustmentScope.CHECK_OUT,
                reason = "缺少下班时间"
            )
        )
        assertEquals(1, checkOutMissing.size)
        assertEquals(
            "调整下班打卡时必须提供下班时间，且不能提供上班时间",
            checkOutMissing.first().message
        )

        // 同时调整但缺少一侧时间
        val bothMissing = validator.validate(
            AdjustAttendanceRequest(
                attendanceDate = date,
                adjustmentScope = AttendanceAdjustmentScope.BOTH,
                checkInAt = date.atTime(9, 0),
                reason = "缺少下班时间"
            )
        )
        assertEquals(1, bothMissing.size)
        assertEquals(
            "同时调整上下班打卡时必须同时提供上班时间和下班时间",
            bothMissing.first().message
        )

        // 下班早于上班
        val reversedOrder = validator.validate(
            AdjustAttendanceRequest(
                attendanceDate = date,
                adjustmentScope = AttendanceAdjustmentScope.BOTH,
                checkInAt = date.atTime(18, 0),
                checkOutAt = date.atTime(9, 0),
                reason = "时间顺序错误"
            )
        )
        assertEquals(1, reversedOrder.size)
        assertEquals("下班时间必须晚于上班时间", reversedOrder.first().message)

        // 时间日期与考勤日期不一致
        val wrongDate = validator.validate(
            AdjustAttendanceRequest(
                attendanceDate = date,
                adjustmentScope = AttendanceAdjustmentScope.BOTH,
                checkInAt = date.plusDays(1).atTime(9, 0),
                checkOutAt = date.plusDays(1).atTime(18, 0),
                reason = "日期不一致"
            )
        )
        assertEquals(2, wrongDate.size)
        assertEquals(
            setOf("上班时间的日期必须与考勤日期一致", "下班时间的日期必须与考勤日期一致"),
            wrongDate.map { it.message }.toSet()
        )

        // 合法请求不应有校验错误
        assertTrue(
            validator.validate(
                AdjustAttendanceRequest(
                    attendanceDate = date,
                    adjustmentScope = AttendanceAdjustmentScope.BOTH,
                    checkInAt = date.atTime(9, 0),
                    checkOutAt = date.atTime(18, 0),
                    reason = "正常调整"
                )
            ).isEmpty()
        )
    }

    /**
     * 调用调整记录查询服务
     */
    private fun searchAdjustments(
        userId: UUID? = null,
        handledBy: UUID? = null,
        adjustmentScope: AttendanceAdjustmentScope? = null,
        source: AttendanceAdjustmentSource? = null,
        status: AttendanceAdjustmentStatus? = null,
        startDate: LocalDate? = null,
        endDate: LocalDate? = null,
        createdAtStart: LocalDateTime? = null,
        createdAtEnd: LocalDateTime? = null,
        page: Int = 0,
        size: Int = 10
    ) = attendanceAdjustmentService.searchAdjustments(
        AttendanceAdjustmentQueryRequest(
            userId = userId,
            handledBy = handledBy,
            adjustmentScope = adjustmentScope,
            source = source,
            status = status,
            startDate = startDate,
            endDate = endDate,
            createdAtStart = createdAtStart,
            createdAtEnd = createdAtEnd,
            page = page,
            size = size
        )
    )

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
