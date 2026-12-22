package com.eggetteluo.oasystem.attendance

import com.eggetteluo.oasystem.department.repository.DepartmentRepository
import com.eggetteluo.oasystem.user.dto.UpdateUserRequest
import com.eggetteluo.oasystem.user.entity.UserEntity
import com.eggetteluo.oasystem.user.enums.UserStatus
import com.eggetteluo.oasystem.user.repository.UserRepository
import com.eggetteluo.oasystem.user.service.UserService
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.domain.PageRequest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.annotation.Transactional
import java.sql.Timestamp
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * 考勤结算候选人查询测试
 */
@SpringBootTest
@Transactional
class AttendanceSettlementCandidateTest {

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var userService: UserService

    @Autowired
    private lateinit var departmentRepository: DepartmentRepository

    @Autowired
    private lateinit var jdbcTemplate: JdbcTemplate

    /**
     * 考勤日当天在职、当天之后才变更或删除的员工都应被选为结算候选人
     */
    @Test
    fun settlementCandidatesMatchUsersActiveOnAttendanceDate() {
        val attendanceDate = LocalDate.of(2026, 12, 21)
        val dayStart = attendanceDate.atStartOfDay()
        val createdAtBefore = attendanceDate.plusDays(1).atStartOfDay()

        val activeUser = createUser(
            status = UserStatus.ACTIVE,
            createdAt = LocalDateTime.of(2026, 12, 10, 9, 0)
        )
        val resignedOnDay = createUser(
            status = UserStatus.RESIGNED,
            statusChangedAt = LocalDateTime.of(2026, 12, 21, 15, 0),
            createdAt = LocalDateTime.of(2026, 12, 10, 9, 0)
        )
        val disabledAfterDay = createUser(
            status = UserStatus.DISABLED,
            statusChangedAt = LocalDateTime.of(2026, 12, 22, 9, 0),
            createdAt = LocalDateTime.of(2026, 12, 10, 9, 0)
        )
        val deletedOnDay = createUser(
            status = UserStatus.ACTIVE,
            deletedAt = LocalDateTime.of(2026, 12, 21, 18, 0),
            createdAt = LocalDateTime.of(2026, 12, 10, 9, 0)
        )
        val resignedBeforeDay = createUser(
            status = UserStatus.RESIGNED,
            statusChangedAt = LocalDateTime.of(2026, 12, 20, 15, 0),
            createdAt = LocalDateTime.of(2026, 12, 10, 9, 0)
        )
        val createdAfterDay = createUser(
            status = UserStatus.ACTIVE,
            createdAt = LocalDateTime.of(2026, 12, 22, 1, 0)
        )
        val deletedBeforeDay = createUser(
            status = UserStatus.ACTIVE,
            deletedAt = LocalDateTime.of(2026, 12, 20, 18, 0),
            createdAt = LocalDateTime.of(2026, 12, 10, 9, 0)
        )

        val candidates = userRepository.findSettlementCandidates(
            activeStatus = UserStatus.ACTIVE,
            createdAtBefore = createdAtBefore,
            dayStart = dayStart,
            pageable = PageRequest.of(0, 100)
        )
        val candidateIds = candidates.content.mapNotNull { it.id }.toSet()

        assertTrue(activeUser in candidateIds)
        assertTrue(resignedOnDay in candidateIds)
        assertTrue(disabledAfterDay in candidateIds)
        assertTrue(deletedOnDay in candidateIds)

        assertFalse(resignedBeforeDay in candidateIds)
        assertFalse(createdAfterDay in candidateIds)
        assertFalse(deletedBeforeDay in candidateIds)
    }

    /**
     * 用户状态发生实际变化时应记录状态变更时间
     */
    @Test
    fun updateUserRecordsStatusChangedAt() {
        val userId = createUser(
            status = UserStatus.ACTIVE,
            createdAt = LocalDateTime.of(2026, 12, 10, 9, 0)
        )
        val beforeUpdate = LocalDateTime.now().minusSeconds(1)

        userService.updateUser(
            id = userId,
            request = UpdateUserRequest(
                realName = "候选人",
                status = UserStatus.RESIGNED
            )
        )

        val updated = userRepository.findById(userId).orElseThrow()
        assertEquals(UserStatus.RESIGNED, updated.status)
        assertNotNull(updated.statusChangedAt)
        assertFalse(updated.statusChangedAt!!.isBefore(beforeUpdate))
    }

    /**
     * 创建测试用户并手动指定创建时间
     */
    private fun createUser(
        status: UserStatus,
        createdAt: LocalDateTime,
        statusChangedAt: LocalDateTime? = null,
        deletedAt: LocalDateTime? = null
    ): UUID {
        val suffix = UUID.randomUUID().toString().take(8)
        val department = departmentRepository.findAll().first()

        val user = UserEntity(
            employeeNo = "C$suffix",
            username = "candidate-$suffix",
            password = "test-password",
            realName = "候选人",
            status = status,
            statusChangedAt = statusChangedAt,
            department = department
        )
        user.deletedAt = deletedAt

        val saved = userRepository.saveAndFlush(user)

        jdbcTemplate.update(
            "UPDATE sys_user SET created_at = ? WHERE id = ?",
            Timestamp.valueOf(createdAt),
            saved.id
        )

        return requireNotNull(saved.id)
    }

}
