package com.eggetteluo.oasystem.attendance

import com.eggetteluo.oasystem.attendance.dto.AttendanceHistoryQueryRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceMonthlyStatisticsQueryRequest
import com.eggetteluo.oasystem.user.dto.CreateUserRequest
import com.eggetteluo.oasystem.user.dto.UpdateUserRequest
import jakarta.validation.Validation
import jakarta.validation.Validator
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 查询 DTO 与服务请求 DTO 的校验注解测试
 */
class AttendanceQueryRequestValidationTest {

    private val validator: Validator = Validation.buildDefaultValidatorFactory().validator

    /**
     * 考勤记录查询：日期范围成对、顺序及分页参数校验
     */
    @Test
    fun historyQueryRequestValidation() {
        assertTrue(validator.validate(AttendanceHistoryQueryRequest()).isEmpty())

        val invalidPage = validator.validate(AttendanceHistoryQueryRequest(page = -1))
        assertEquals(1, invalidPage.size)
        assertEquals("页码不能小于 0", invalidPage.first().message)

        val invalidMinSize = validator.validate(AttendanceHistoryQueryRequest(size = 0))
        assertEquals(1, invalidMinSize.size)
        assertEquals("每页记录数不能小于 1", invalidMinSize.first().message)

        val invalidMaxSize = validator.validate(AttendanceHistoryQueryRequest(size = 101))
        assertEquals(1, invalidMaxSize.size)
        assertEquals("每页记录数不能超过 100", invalidMaxSize.first().message)

        // 只传一端日期
        val missingEndDate = validator.validate(
            AttendanceHistoryQueryRequest(startDate = LocalDate.of(2026, 12, 1))
        )
        assertEquals(1, missingEndDate.size)
        assertEquals("开始日期和结束日期必须同时提供", missingEndDate.first().message)

        val missingStartDate = validator.validate(
            AttendanceHistoryQueryRequest(endDate = LocalDate.of(2026, 12, 31))
        )
        assertEquals(1, missingStartDate.size)
        assertEquals("开始日期和结束日期必须同时提供", missingStartDate.first().message)

        // 开始日期晚于结束日期
        val reversedRange = validator.validate(
            AttendanceHistoryQueryRequest(
                startDate = LocalDate.of(2026, 12, 23),
                endDate = LocalDate.of(2026, 12, 22)
            )
        )
        assertEquals(1, reversedRange.size)
        assertEquals("开始日期不能晚于结束日期", reversedRange.first().message)

        // 正常日期范围
        assertTrue(
            validator.validate(
                AttendanceHistoryQueryRequest(
                    startDate = LocalDate.of(2026, 12, 1),
                    endDate = LocalDate.of(2026, 12, 31)
                )
            ).isEmpty()
        )
    }

    /**
     * 月度统计查询：年份与月份校验
     */
    @Test
    fun monthlyStatisticsQueryRequestValidation() {
        assertTrue(
            validator.validate(
                AttendanceMonthlyStatisticsQueryRequest(year = 2026, month = 12)
            ).isEmpty()
        )

        listOf(0, 13).forEach { month ->
            val violations = validator.validate(
                AttendanceMonthlyStatisticsQueryRequest(year = 2026, month = month)
            )
            assertEquals(1, violations.size)
            assertEquals("月份必须在 1 到 12 之间", violations.first().message)
        }

        listOf(0, Int.MAX_VALUE).forEach { year ->
            val violations = validator.validate(
                AttendanceMonthlyStatisticsQueryRequest(year = year, month = 12)
            )
            assertEquals(1, violations.size)
            assertEquals("年份不合法", violations.first().message)
        }
    }

    /**
     * 创建用户：必填项、格式与角色列表校验
     */
    @Test
    fun createUserRequestValidation() {
        val valid = CreateUserRequest(
            username = "zhangsan",
            password = "123456",
            realName = "张三",
            email = "zhangsan@example.com",
            phone = "13800000000",
            departmentId = UUID.randomUUID()
        )
        assertTrue(validator.validate(valid).isEmpty())

        val blank = CreateUserRequest(
            username = " ",
            password = " ",
            realName = " ",
            email = "not-an-email",
            departmentId = UUID.randomUUID(),
            roleIds = emptyList()
        )
        assertEquals(
            setOf("账号不能为空", "密码不能为空", "姓名不能为空", "邮箱格式不正确", "请至少选择一个角色"),
            validator.validate(blank).map { it.message }.toSet()
        )
    }

    /**
     * 更新用户：角色列表传入空集合应被拒绝
     */
    @Test
    fun updateUserRequestRejectsEmptyRoleIds() {
        val emptyRoles = UpdateUserRequest(
            realName = "张三",
            roleIds = emptyList()
        )
        assertEquals(
            listOf("请至少选择一个角色"),
            validator.validate(emptyRoles).map { it.message }
        )

        // 不传 roleIds 或传非空列表均合法
        assertTrue(validator.validate(UpdateUserRequest(realName = "张三")).isEmpty())
        assertTrue(
            validator.validate(
                UpdateUserRequest(realName = "张三", roleIds = listOf(UUID.randomUUID()))
            ).isEmpty()
        )
    }

}
