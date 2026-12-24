package com.eggetteluo.oasystem.attendance

import com.eggetteluo.oasystem.attendance.config.AttendanceProperties
import com.eggetteluo.oasystem.attendance.dto.AdjustAttendanceRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceAdjustmentResponse
import com.eggetteluo.oasystem.attendance.dto.AttendancePendingQueryRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceRequestQueryRequest
import com.eggetteluo.oasystem.attendance.dto.ReviewAttendanceRequest
import com.eggetteluo.oasystem.attendance.dto.SubmitAttendanceRequest
import com.eggetteluo.oasystem.attendance.entity.AttendanceRecordEntity
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentScope
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentSource
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentStatus
import com.eggetteluo.oasystem.attendance.enums.CheckInStatus
import com.eggetteluo.oasystem.attendance.enums.CheckOutStatus
import com.eggetteluo.oasystem.attendance.repository.AttendanceAdjustmentRepository
import com.eggetteluo.oasystem.attendance.repository.AttendanceRepository
import com.eggetteluo.oasystem.attendance.service.AttendanceAdjustmentService
import com.eggetteluo.oasystem.attendance.service.AttendanceRequestService
import com.eggetteluo.oasystem.auth.principal.LoginUserPrincipal
import com.eggetteluo.oasystem.common.exception.BusinessException
import com.eggetteluo.oasystem.department.entity.DepartmentEntity
import com.eggetteluo.oasystem.department.repository.DepartmentRepository
import com.eggetteluo.oasystem.user.entity.UserEntity
import com.eggetteluo.oasystem.user.repository.UserRepository
import jakarta.validation.Validator
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.transaction.annotation.Transactional
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 员工补卡申请与两级审批流程测试
 *
 * 初审资格以申请人所在部门的 leaderId 为准，与用户角色、权限无关；
 * 补卡时间统一取系统配置的上下班时间。
 */
@SpringBootTest
@Transactional
class AttendanceRequestServiceTest {

    @Autowired
    private lateinit var attendanceRequestService: AttendanceRequestService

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

    @Autowired
    private lateinit var attendanceProperties: AttendanceProperties

    @AfterEach
    fun clearSecurityContext() {
        SecurityContextHolder.clearContext()
    }

    /**
     * 提交补卡申请应生成待初审记录，时间取系统上下班配置，且不直接修改考勤记录
     */
    @Test
    fun submitCreatesPendingRequestWithoutChangingAttendance() {
        val department = createDepartment()
        val employee = createUser(department)
        val day = recentWorkingDays()[0]
        val existingRecord = saveMissingRecord(employee, day)

        loginAs(employee)
        val response = attendanceRequestService.submit(
            SubmitAttendanceRequest(
                attendanceDate = day,
                adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                reason = "  忘记打卡  "
            )
        )

        assertEquals(AttendanceAdjustmentSource.EMPLOYEE_REQUEST, response.source)
        assertEquals(AttendanceAdjustmentStatus.PENDING, response.status)
        assertEquals(employee, response.initiatorId)
        assertEquals(employee, response.userId)
        assertEquals(existingRecord.id, response.attendanceRecordId)
        assertEquals(day.atTime(attendanceProperties.workStart), response.afterCheckInAt)
        assertNull(response.afterCheckOutAt)
        assertNull(response.beforeCheckInAt)
        assertNull(response.beforeCheckOutAt)
        assertNull(response.firstReviewerId)
        assertNull(response.firstReviewedAt)
        assertNull(response.handledBy)
        assertNull(response.handledAt)
        assertNull(response.rejectReason)
        assertEquals("忘记打卡", response.reason)

        // 审批通过前不改动考勤记录
        val record = attendanceRepository.findById(existingRecord.id!!).orElseThrow()
        assertNull(record.checkInAt)
        assertEquals(CheckInStatus.MISSING, record.checkInStatus)
        assertEquals(CheckOutStatus.MISSING, record.checkOutStatus)
    }

    /**
     * 只能申请过去的工作日，周末、今天和未来日期应被拒绝
     */
    @Test
    fun submitRejectsInvalidDates() {
        val department = createDepartment()
        val employee = createUser(department)
        loginAs(employee)

        val today = LocalDate.now()
        val todayError = assertFailsWith<BusinessException> {
            attendanceRequestService.submit(
                SubmitAttendanceRequest(
                    attendanceDate = today,
                    adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                    reason = "当天补卡"
                )
            )
        }
        assertEquals(400, todayError.code)
        assertEquals("补卡申请只能针对今天之前的考勤日期", todayError.message)

        val futureDay = recentWorkingDays().first().plusDays(1).let { candidate ->
            var date = candidate
            while (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) {
                date = date.plusDays(1)
            }
            date
        }
        val futureError = assertFailsWith<BusinessException> {
            attendanceRequestService.submit(
                SubmitAttendanceRequest(
                    attendanceDate = futureDay,
                    adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                    reason = "未来补卡"
                )
            )
        }
        assertEquals(400, futureError.code)
        assertEquals("补卡申请只能针对今天之前的考勤日期", futureError.message)

        val weekend = recentWeekend()
        val weekendError = assertFailsWith<BusinessException> {
            attendanceRequestService.submit(
                SubmitAttendanceRequest(
                    attendanceDate = weekend,
                    adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                    reason = "周末补卡"
                )
            )
        }
        assertEquals(400, weekendError.code)
        assertEquals("该日期不是工作日，不能申请补卡", weekendError.message)
    }

    /**
     * 同一员工同一考勤日期已有待审批申请时禁止重复提交
     */
    @Test
    fun submitRejectsDuplicatePendingRequest() {
        val department = createDepartment()
        val employee = createUser(department)
        val day = recentWorkingDays()[0]
        loginAs(employee)

        attendanceRequestService.submit(
            SubmitAttendanceRequest(
                attendanceDate = day,
                adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                reason = "第一次申请"
            )
        )

        val error = assertFailsWith<BusinessException> {
            attendanceRequestService.submit(
                SubmitAttendanceRequest(
                    attendanceDate = day,
                    adjustmentScope = AttendanceAdjustmentScope.CHECK_OUT,
                    reason = "重复申请"
                )
            )
        }
        assertEquals(409, error.code)
        assertEquals("该日期已有待审批的补卡申请", error.message)
    }

    /**
     * 员工本人可撤销待审批申请，撤销后可以重新提交
     */
    @Test
    fun cancelPendingRequestAndResubmit() {
        val department = createDepartment()
        val employee = createUser(department)
        val other = createUser(department)
        val leader = createUser(department)
        setLeader(department, leader)
        val day = recentWorkingDays()[0]

        loginAs(employee)
        val submitted = attendanceRequestService.submit(
            SubmitAttendanceRequest(
                attendanceDate = day,
                adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                reason = "忘记打卡"
            )
        )

        // 其他员工不能撤销
        loginAs(other)
        val otherCancel = assertFailsWith<BusinessException> {
            attendanceRequestService.cancel(submitted.id)
        }
        assertEquals(403, otherCancel.code)
        assertEquals("只能撤销自己的补卡申请", otherCancel.message)

        // 本人撤销 PENDING 申请
        loginAs(employee)
        val cancelled = attendanceRequestService.cancel(submitted.id)
        assertEquals(AttendanceAdjustmentStatus.CANCELLED, cancelled.status)

        // 撤销后可重新提交
        val resubmitted = attendanceRequestService.submit(
            SubmitAttendanceRequest(
                attendanceDate = day,
                adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                reason = "重新申请"
            )
        )
        assertEquals(AttendanceAdjustmentStatus.PENDING, resubmitted.status)

        // 部门负责人初审通过后进入 PENDING_HR，申请人仍可撤销
        loginAs(leader)
        attendanceRequestService.managerReview(
            resubmitted.id,
            ReviewAttendanceRequest(approved = true)
        )
        loginAs(employee)
        val cancelledAfterFirstReview = attendanceRequestService.cancel(resubmitted.id)
        assertEquals(AttendanceAdjustmentStatus.CANCELLED, cancelledAfterFirstReview.status)
    }

    /**
     * 部门负责人初审通过后进入待 HR 终审状态，且不修改考勤记录
     */
    @Test
    fun managerApproveMovesRequestToPendingHr() {
        val department = createDepartment()
        val employee = createUser(department)
        val leader = createUser(department)
        setLeader(department, leader)
        val day = recentWorkingDays()[0]
        val record = saveMissingRecord(employee, day)

        val submitted = submitAs(employee, day)
        loginAs(leader)
        val approved = attendanceRequestService.managerReview(
            submitted.id,
            ReviewAttendanceRequest(approved = true)
        )

        assertEquals(AttendanceAdjustmentStatus.PENDING_HR, approved.status)
        assertEquals(leader, approved.firstReviewerId)
        assertNotNull(approved.firstReviewedAt)
        assertNull(approved.handledBy)
        assertNull(approved.handledAt)
        assertNull(approved.rejectReason)

        val unchanged = attendanceRepository.findById(record.id!!).orElseThrow()
        assertNull(unchanged.checkInAt)
        assertEquals(CheckInStatus.MISSING, unchanged.checkInStatus)
    }

    /**
     * 部门负责人初审驳回后流程结束，并记录驳回人、时间和原因
     */
    @Test
    fun managerRejectEndsRequest() {
        val department = createDepartment()
        val employee = createUser(department)
        val leader = createUser(department)
        setLeader(department, leader)
        val day = recentWorkingDays()[0]
        val record = saveMissingRecord(employee, day)

        val submitted = submitAs(employee, day)
        loginAs(leader)
        val rejected = attendanceRequestService.managerReview(
            submitted.id,
            ReviewAttendanceRequest(
                approved = false,
                rejectReason = "  证明材料不足  "
            )
        )

        assertEquals(AttendanceAdjustmentStatus.REJECTED, rejected.status)
        assertEquals(leader, rejected.firstReviewerId)
        assertNotNull(rejected.firstReviewedAt)
        assertEquals(leader, rejected.handledBy)
        assertNotNull(rejected.handledAt)
        assertEquals("证明材料不足", rejected.rejectReason)

        val unchanged = attendanceRepository.findById(record.id!!).orElseThrow()
        assertNull(unchanged.checkInAt)
        assertEquals(CheckInStatus.MISSING, unchanged.checkInStatus)

        // 驳回后可重新提交
        loginAs(employee)
        val resubmitted = attendanceRequestService.submit(
            SubmitAttendanceRequest(
                attendanceDate = day,
                adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                reason = "补充材料后重新申请"
            )
        )
        assertEquals(AttendanceAdjustmentStatus.PENDING, resubmitted.status)
    }

    /**
     * 初审资格只看申请人所在部门的 leaderId，不看角色或权限；其他部门负责人不可初审
     */
    @Test
    fun managerReviewChecksDepartmentLeaderOnly() {
        val departmentA = createDepartment()
        val departmentB = createDepartment()
        val employee = createUser(departmentA)
        val nonLeaderSameDept = createUser(departmentA)
        val leaderA = createUser(departmentA)
        val leaderB = createUser(departmentB)
        val admin = createUser(departmentB)
        setLeader(departmentA, leaderA)
        setLeader(departmentB, leaderB)
        val day = recentWorkingDays()[0]

        val submitted = submitAs(employee, day)

        // 同部门普通员工即使拥有 MANAGER/ADMIN 角色和初审权限，不是负责人也不能初审
        loginAs(
            nonLeaderSameDept,
            "ROLE_EMPLOYEE",
            "ROLE_MANAGER",
            "ROLE_ADMIN",
            "attendance:request:review"
        )
        val nonLeaderError = assertFailsWith<BusinessException> {
            attendanceRequestService.managerReview(submitted.id, ReviewAttendanceRequest(approved = true))
        }
        assertEquals(403, nonLeaderError.code)
        assertEquals("仅申请人所在部门的负责人可初审补卡申请", nonLeaderError.message)

        // 其他部门负责人不能初审
        loginAs(leaderB, "ROLE_MANAGER", "attendance:request:review")
        val otherDeptError = assertFailsWith<BusinessException> {
            attendanceRequestService.managerReview(submitted.id, ReviewAttendanceRequest(approved = true))
        }
        assertEquals(403, otherDeptError.code)
        assertEquals("仅申请人所在部门的负责人可初审补卡申请", otherDeptError.message)

        // 管理员不是该部门负责人时同样不能跨数据范围初审
        loginAs(admin, "ROLE_ADMIN", "attendance:request:review")
        val adminError = assertFailsWith<BusinessException> {
            attendanceRequestService.managerReview(submitted.id, ReviewAttendanceRequest(approved = true))
        }
        assertEquals(403, adminError.code)
        assertEquals("仅申请人所在部门的负责人可初审补卡申请", adminError.message)

        // 部门负责人没有任何角色/权限也应可初审；角色信息不参与数据权限判断
        loginAs(leaderA)
        val approved = attendanceRequestService.managerReview(
            submitted.id,
            ReviewAttendanceRequest(approved = true)
        )
        assertEquals(AttendanceAdjustmentStatus.PENDING_HR, approved.status)
        assertEquals(leaderA, approved.firstReviewerId)

        // 已进入 PENDING_HR 后不能再次初审
        val repeatedError = assertFailsWith<BusinessException> {
            attendanceRequestService.managerReview(submitted.id, ReviewAttendanceRequest(approved = true))
        }
        assertEquals(409, repeatedError.code)
        assertEquals("当前申请不在待部门负责人初审状态", repeatedError.message)

        // 部门负责人不能审批自己的申请
        val ownSubmitted = submitAs(leaderA, recentWorkingDays()[1])
        loginAs(leaderA)
        val selfError = assertFailsWith<BusinessException> {
            attendanceRequestService.managerReview(ownSubmitted.id, ReviewAttendanceRequest(approved = true))
        }
        assertEquals(403, selfError.code)
        assertEquals("不能审批自己的补卡申请", selfError.message)
    }

    /**
     * HR 终审通过后应按系统上下班时间更新已有考勤记录并重新计算状态
     */
    @Test
    fun hrApproveAppliesSystemTimesToExistingRecord() {
        val department = createDepartment()
        val employee = createUser(department)
        val leader = createUser(department)
        setLeader(department, leader)
        val hr = UUID.randomUUID()
        val day = recentWorkingDays()[0]
        val record = saveMissingRecord(employee, day)

        val submitted = submitAs(
            employee = employee,
            date = day,
            scope = AttendanceAdjustmentScope.BOTH
        )
        assertEquals(AttendanceAdjustmentStatus.PENDING, submitted.status)
        assertEquals(day.atTime(attendanceProperties.workStart), submitted.afterCheckInAt)
        assertEquals(day.atTime(attendanceProperties.workEnd), submitted.afterCheckOutAt)

        // 未经初审不能终审
        loginAs(hr, "ROLE_HR", "attendance:request:approve")
        val earlyError = assertFailsWith<BusinessException> {
            attendanceRequestService.hrReview(submitted.id, ReviewAttendanceRequest(approved = true))
        }
        assertEquals(409, earlyError.code)
        assertEquals("当前申请不在待 HR 终审状态", earlyError.message)

        loginAs(leader)
        attendanceRequestService.managerReview(submitted.id, ReviewAttendanceRequest(approved = true))

        loginAs(hr, "ROLE_HR", "attendance:request:approve")
        val approved = attendanceRequestService.hrReview(
            submitted.id,
            ReviewAttendanceRequest(approved = true)
        )

        assertEquals(AttendanceAdjustmentStatus.APPROVED, approved.status)
        assertEquals(leader, approved.firstReviewerId)
        assertEquals(hr, approved.handledBy)
        assertNotNull(approved.handledAt)
        assertNull(approved.rejectReason)
        assertEquals(record.id, approved.attendanceRecordId)
        assertEquals(day.atTime(attendanceProperties.workStart), approved.afterCheckInAt)
        assertEquals(day.atTime(attendanceProperties.workEnd), approved.afterCheckOutAt)

        val updated = attendanceRepository.findById(record.id!!).orElseThrow()
        assertEquals(day.atTime(attendanceProperties.workStart), updated.checkInAt)
        assertEquals(day.atTime(attendanceProperties.workEnd), updated.checkOutAt)
        assertEquals(CheckInStatus.NORMAL, updated.checkInStatus)
        assertEquals(0, updated.lateMinutes)
        assertEquals(CheckOutStatus.NORMAL, updated.checkOutStatus)
        assertEquals(0, updated.earlyLeaveMinutes)

        // 生效前快照为审批时考勤记录的实际状态
        val savedAdjustment = attendanceAdjustmentRepository
            .findByIdAndDeletedAtIsNull(approved.id)!!
        assertNull(savedAdjustment.beforeCheckInAt)
        assertNull(savedAdjustment.beforeCheckOutAt)

        // 已生效的申请不能撤销
        loginAs(employee)
        val cancelError = assertFailsWith<BusinessException> {
            attendanceRequestService.cancel(approved.id)
        }
        assertEquals(409, cancelError.code)
        assertEquals("当前申请状态不可撤销", cancelError.message)
    }

    /**
     * HR 终审通过时考勤记录不存在则新建记录，未补卡的一侧标记缺卡
     */
    @Test
    fun hrApproveCreatesRecordWhenAbsent() {
        val department = createDepartment()
        val employee = createUser(department)
        val leader = createUser(department)
        setLeader(department, leader)
        val hr = createUser(department)
        val days = recentWorkingDays()

        val checkInRequest = submitAs(
            employee = employee,
            date = days[0],
            scope = AttendanceAdjustmentScope.CHECK_IN
        )
        approveByManagerAndHr(checkInRequest.id, leader, hr)

        val checkInRecord = attendanceRepository
            .findByUserIdAndAttendanceDateAndDeletedAtIsNull(employee, days[0])
        assertNotNull(checkInRecord)
        assertEquals(days[0].atTime(attendanceProperties.workStart), checkInRecord.checkInAt)
        assertEquals(CheckInStatus.NORMAL, checkInRecord.checkInStatus)
        assertNull(checkInRecord.checkOutAt)
        assertEquals(CheckOutStatus.MISSING, checkInRecord.checkOutStatus)

        // 仅补下班卡且原记录不存在
        val checkOutRequest = submitAs(
            employee = employee,
            date = days[1],
            scope = AttendanceAdjustmentScope.CHECK_OUT
        )
        approveByManagerAndHr(checkOutRequest.id, leader, hr)

        val checkOutRecord = attendanceRepository
            .findByUserIdAndAttendanceDateAndDeletedAtIsNull(employee, days[1])
        assertNotNull(checkOutRecord)
        assertNull(checkOutRecord.checkInAt)
        assertEquals(CheckInStatus.MISSING, checkOutRecord.checkInStatus)
        assertEquals(days[1].atTime(attendanceProperties.workEnd), checkOutRecord.checkOutAt)
        assertEquals(CheckOutStatus.NORMAL, checkOutRecord.checkOutStatus)
    }

    /**
     * HR 终审驳回不修改考勤记录，并记录驳回原因
     */
    @Test
    fun hrRejectDoesNotModifyAttendance() {
        val department = createDepartment()
        val employee = createUser(department)
        val leader = createUser(department)
        setLeader(department, leader)
        val hr = createUser(department)
        val day = recentWorkingDays()[0]
        val record = saveMissingRecord(employee, day)

        val submitted = submitAs(employee, day)
        loginAs(leader)
        attendanceRequestService.managerReview(submitted.id, ReviewAttendanceRequest(approved = true))

        loginAs(hr, "ROLE_HR", "attendance:request:approve")
        val rejected = attendanceRequestService.hrReview(
            submitted.id,
            ReviewAttendanceRequest(
                approved = false,
                rejectReason = "  补卡时间与门禁记录不符  "
            )
        )

        assertEquals(AttendanceAdjustmentStatus.REJECTED, rejected.status)
        assertEquals(hr, rejected.handledBy)
        assertNotNull(rejected.handledAt)
        assertEquals("补卡时间与门禁记录不符", rejected.rejectReason)

        val unchanged = attendanceRepository.findById(record.id!!).orElseThrow()
        assertNull(unchanged.checkInAt)
        assertEquals(CheckInStatus.MISSING, unchanged.checkInStatus)
        assertEquals(CheckOutStatus.MISSING, unchanged.checkOutStatus)
    }

    /**
     * 任何人都不能终审自己的补卡申请
     */
    @Test
    fun hrCannotReviewOwnRequest() {
        val department = createDepartment()
        val hr = createUser(department)
        val leader = createUser(department)
        setLeader(department, leader)
        val day = recentWorkingDays()[0]

        val submitted = submitAs(hr, day)
        loginAs(leader)
        attendanceRequestService.managerReview(submitted.id, ReviewAttendanceRequest(approved = true))

        loginAs(hr, "ROLE_HR", "attendance:request:approve")
        val error = assertFailsWith<BusinessException> {
            attendanceRequestService.hrReview(submitted.id, ReviewAttendanceRequest(approved = true))
        }
        assertEquals(403, error.code)
        assertEquals("不能审批自己的补卡申请", error.message)
    }

    /**
     * 待审批列表按部门负责人数据关系限定范围，并按状态、日期范围筛选和分页
     */
    @Test
    fun pendingListsAreScopedByDepartmentLeader() {
        val departmentA = createDepartment()
        val departmentB = createDepartment()
        val employeeA1 = createUser(departmentA)
        val employeeA2 = createUser(departmentA)
        val employeeB = createUser(departmentB)
        val leaderA = createUser(departmentA)
        val leaderB = createUser(departmentB)
        val outsider = createUser(departmentB)
        setLeader(departmentA, leaderA)
        setLeader(departmentB, leaderB)
        val hr = createUser(departmentB)
        val days = recentWorkingDays()

        val requestA1 = submitAs(employeeA1, days[0])
        val requestA2 = submitAs(employeeA2, days[1])
        val requestB = submitAs(employeeB, days[0])

        // 部门 A 负责人只能看到本部门待初审申请，即使没有 MANAGER 角色
        loginAs(leaderA)
        val managerPending = attendanceRequestService.getPendingManagerRequests(
            AttendancePendingQueryRequest()
        )
        assertEquals(2, managerPending.totalElements)
        assertEquals(
            setOf(requestA1.id, requestA2.id),
            managerPending.content.map { it.id }.toSet()
        )

        // 日期范围筛选
        val byDate = attendanceRequestService.getPendingManagerRequests(
            AttendancePendingQueryRequest(startDate = days[1], endDate = days[1])
        )
        assertEquals(1, byDate.totalElements)
        assertEquals(requestA2.id, byDate.content.first().id)

        // 分页
        val firstPage = attendanceRequestService.getPendingManagerRequests(
            AttendancePendingQueryRequest(page = 0, size = 1)
        )
        assertEquals(2, firstPage.totalElements)
        assertEquals(1, firstPage.content.size)
        assertEquals(2, firstPage.totalPages)
        assertTrue(firstPage.content.first().id in setOf(requestA1.id, requestA2.id))

        // 部门 B 负责人只看到本部门申请
        loginAs(leaderB)
        val leaderBPending = attendanceRequestService.getPendingManagerRequests(
            AttendancePendingQueryRequest()
        )
        assertEquals(listOf(requestB.id), leaderBPending.content.map { it.id })

        // 非任何部门负责人，即使拥有 ADMIN 角色也看不到任何待初审申请
        loginAs(outsider, "ROLE_ADMIN", "ROLE_MANAGER", "attendance:request:review")
        val outsiderPending = attendanceRequestService.getPendingManagerRequests(
            AttendancePendingQueryRequest()
        )
        assertEquals(0, outsiderPending.totalElements)
        assertTrue(outsiderPending.content.isEmpty())

        // 初审通过后，负责人待初审列表不再包含该申请，HR 待终审列表出现
        loginAs(leaderA)
        attendanceRequestService.managerReview(requestA1.id, ReviewAttendanceRequest(approved = true))

        val managerPendingAfter = attendanceRequestService.getPendingManagerRequests(
            AttendancePendingQueryRequest()
        )
        assertEquals(listOf(requestA2.id), managerPendingAfter.content.map { it.id })

        loginAs(hr, "ROLE_HR", "attendance:request:approve")
        val hrPending = attendanceRequestService.getPendingHrRequests(AttendancePendingQueryRequest())
        assertEquals(1, hrPending.totalElements)
        assertEquals(requestA1.id, hrPending.content.first().id)

        attendanceRequestService.hrReview(requestA1.id, ReviewAttendanceRequest(approved = true))

        val hrPendingAfter = attendanceRequestService.getPendingHrRequests(AttendancePendingQueryRequest())
        assertEquals(0, hrPendingAfter.totalElements)
        assertTrue(hrPendingAfter.content.isEmpty())
    }

    /**
     * 本人申请列表与详情仅限本人查看
     */
    @Test
    fun myRequestsOnlyReturnOwnRequests() {
        val department = createDepartment()
        val employee1 = createUser(department)
        val employee2 = createUser(department)
        val days = recentWorkingDays()

        val first = submitAs(employee1, days[0])
        val second = submitAs(employee1, days[1])
        val other = submitAs(employee2, days[0])

        loginAs(employee1)

        val all = attendanceRequestService.getMyRequests(AttendanceRequestQueryRequest())
        assertEquals(2, all.totalElements)
        assertEquals(setOf(first.id, second.id), all.content.map { it.id }.toSet())

        val byStatus = attendanceRequestService.getMyRequests(
            AttendanceRequestQueryRequest(status = AttendanceAdjustmentStatus.APPROVED)
        )
        assertEquals(0, byStatus.totalElements)

        val byDate = attendanceRequestService.getMyRequests(
            AttendanceRequestQueryRequest(startDate = days[0], endDate = days[0])
        )
        assertEquals(1, byDate.totalElements)
        assertEquals(first.id, byDate.content.first().id)

        val ownDetail = attendanceRequestService.getMyRequestDetail(first.id)
        assertEquals(first.id, ownDetail.id)

        val otherDetailError = assertFailsWith<BusinessException> {
            attendanceRequestService.getMyRequestDetail(other.id)
        }
        assertEquals(404, otherDetailError.code)
        assertEquals("补卡申请不存在", otherDetailError.message)

        // 他人申请不出现在本人列表中
        val notFound = assertFailsWith<BusinessException> {
            attendanceRequestService.getMyRequestDetail(UUID.randomUUID())
        }
        assertEquals(404, notFound.code)
    }

    /**
     * HR 手动调整记录不属于补卡申请，不应出现在本人补卡申请列表中
     */
    @Test
    fun hrManualAdjustmentsAreExcludedFromMyRequests() {
        val department = createDepartment()
        val employee = createUser(department)
        val hr = createUser(department)
        val day = recentWorkingDays()[0]

        loginAs(hr, "ROLE_HR", "attendance:adjust")
        attendanceAdjustmentService.hrAdjust(
            userId = employee,
            request = AdjustAttendanceRequest(
                attendanceDate = day,
                adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                checkInAt = day.atTime(9, 0),
                reason = "HR 直接修正"
            )
        )

        loginAs(employee)
        val myRequests = attendanceRequestService.getMyRequests(AttendanceRequestQueryRequest())
        assertEquals(0, myRequests.totalElements)
    }

    /**
     * 补卡申请与审批请求 DTO 的结构性校验应生效
     */
    @Test
    fun requestDtoValidation() {
        val day = recentWorkingDays()[0]

        val blankReason = validator.validate(
            SubmitAttendanceRequest(
                attendanceDate = day,
                adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                reason = "   "
            )
        )
        assertEquals(1, blankReason.size)
        assertEquals("补卡原因不能为空", blankReason.first().message)

        val tooLongReason = validator.validate(
            SubmitAttendanceRequest(
                attendanceDate = day,
                adjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
                reason = "a".repeat(501)
            )
        )
        assertEquals(1, tooLongReason.size)
        assertEquals("补卡原因不能超过500个字符", tooLongReason.first().message)

        val valid = validator.validate(
            SubmitAttendanceRequest(
                attendanceDate = day,
                adjustmentScope = AttendanceAdjustmentScope.BOTH,
                reason = "正常补卡"
            )
        )
        assertTrue(valid.isEmpty())

        // 审批请求
        val rejectWithoutReason = validator.validate(
            ReviewAttendanceRequest(approved = false)
        )
        assertEquals(1, rejectWithoutReason.size)
        assertEquals("驳回申请时必须填写驳回原因", rejectWithoutReason.first().message)

        val approvedWithNoReason = validator.validate(
            ReviewAttendanceRequest(approved = true)
        )
        assertTrue(approvedWithNoReason.isEmpty())

        val tooLongRejectReason = validator.validate(
            ReviewAttendanceRequest(approved = false, rejectReason = "a".repeat(501))
        )
        assertEquals(1, tooLongRejectReason.size)
        assertEquals("驳回原因不能超过500个字符", tooLongRejectReason.first().message)

        // 查询 DTO
        val invalidQuery = validator.validate(
            AttendanceRequestQueryRequest(
                startDate = day,
                endDate = day.minusDays(1),
                page = -1,
                size = 101
            )
        )
        assertEquals(3, invalidQuery.size)

        val invalidPendingQuery = validator.validate(
            AttendancePendingQueryRequest(startDate = day, endDate = day.minusDays(1))
        )
        assertEquals(1, invalidPendingQuery.size)
        assertEquals("开始日期不能晚于结束日期", invalidPendingQuery.first().message)
    }

    /**
     * 提交补卡申请
     */
    private fun submitAs(
        employee: UUID,
        date: LocalDate,
        scope: AttendanceAdjustmentScope = AttendanceAdjustmentScope.CHECK_IN,
        reason: String = "忘记打卡"
    ): AttendanceAdjustmentResponse {
        loginAs(employee)
        return attendanceRequestService.submit(
            SubmitAttendanceRequest(
                attendanceDate = date,
                adjustmentScope = scope,
                reason = reason
            )
        )
    }

    /**
     * 完成部门负责人初审与 HR 终审通过
     */
    private fun approveByManagerAndHr(requestId: UUID, leader: UUID, hr: UUID) {
        loginAs(leader)
        attendanceRequestService.managerReview(requestId, ReviewAttendanceRequest(approved = true))

        loginAs(hr, "ROLE_HR", "attendance:request:approve")
        attendanceRequestService.hrReview(requestId, ReviewAttendanceRequest(approved = true))
    }

    /**
     * 创建测试部门
     */
    private fun createDepartment(): DepartmentEntity {
        val suffix = UUID.randomUUID().toString().take(8)
        return departmentRepository.saveAndFlush(
            DepartmentEntity(name = "test-dept-$suffix")
        )
    }

    /**
     * 设置部门负责人
     */
    private fun setLeader(department: DepartmentEntity, leaderId: UUID) {
        department.leaderId = leaderId
        departmentRepository.saveAndFlush(department)
    }

    /**
     * 创建测试员工
     */
    private fun createUser(department: DepartmentEntity): UUID {
        val suffix = UUID.randomUUID().toString().take(8)
        val user = UserEntity(
            employeeNo = "T$suffix",
            username = "request-$suffix",
            password = "test-password",
            realName = "补卡测试员工",
            department = department
        )
        return requireNotNull(userRepository.saveAndFlush(user).id)
    }

    /**
     * 保存一条上下班均缺卡的考勤记录
     */
    private fun saveMissingRecord(userId: UUID, date: LocalDate): AttendanceRecordEntity {
        return attendanceRepository.saveAndFlush(
            AttendanceRecordEntity(
                userId = userId,
                attendanceDate = date,
                checkInStatus = CheckInStatus.MISSING,
                checkOutStatus = CheckOutStatus.MISSING
            )
        )
    }

    /**
     * 模拟当前登录用户
     */
    private fun loginAs(userId: UUID, vararg authorities: String) {
        val principal = LoginUserPrincipal(userId, "user-$userId")
        val granted = authorities.map { SimpleGrantedAuthority(it) }
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(principal, null, granted)
    }

    /**
     * 获取最近若干个工作日（不含今天），按日期从近到远排列
     */
    private fun recentWorkingDays(): List<LocalDate> {
        val result = mutableListOf<LocalDate>()
        var date = LocalDate.now().minusDays(1)
        while (result.size < 5) {
            if (date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY) {
                result.add(date)
            }
            date = date.minusDays(1)
        }
        return result
    }

    /**
     * 获取最近的一个周末日期（不含今天）
     */
    private fun recentWeekend(): LocalDate {
        var date = LocalDate.now().minusDays(1)
        while (date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY) {
            date = date.minusDays(1)
        }
        return date
    }

}
