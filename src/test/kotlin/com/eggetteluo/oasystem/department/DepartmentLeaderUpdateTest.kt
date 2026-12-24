package com.eggetteluo.oasystem.department

import com.eggetteluo.oasystem.common.exception.BusinessException
import com.eggetteluo.oasystem.common.exception.GlobalExceptionHandler
import com.eggetteluo.oasystem.department.controller.DepartmentController
import com.eggetteluo.oasystem.department.dto.UpdateDeptLeaderRequest
import com.eggetteluo.oasystem.department.entity.DepartmentEntity
import com.eggetteluo.oasystem.department.repository.DepartmentRepository
import com.eggetteluo.oasystem.department.service.DepartmentService
import com.eggetteluo.oasystem.user.entity.UserEntity
import com.eggetteluo.oasystem.user.enums.UserStatus
import com.eggetteluo.oasystem.user.repository.UserRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/**
 * 修改部门负责人接口测试
 */
@SpringBootTest
@Transactional
class DepartmentLeaderUpdateTest {

    @Autowired
    private lateinit var departmentService: DepartmentService

    @Autowired
    private lateinit var departmentRepository: DepartmentRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    private lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(DepartmentController(departmentService))
            .setControllerAdvice(GlobalExceptionHandler())
            .build()
    }

    /**
     * 可以设置部门负责人，也可以传 null 解除负责人
     */
    @Test
    fun updateLeaderSetsAndClearsLeader() {
        val department = createDepartment()
        val leader = createUser(department)

        val updated = departmentService.updateLeader(
            department.id!!,
            UpdateDeptLeaderRequest(leaderId = leader)
        )
        assertEquals(leader, updated.leaderId)
        assertEquals(leader, departmentRepository.findById(department.id!!).orElseThrow().leaderId)

        val cleared = departmentService.updateLeader(
            department.id!!,
            UpdateDeptLeaderRequest(leaderId = null)
        )
        assertNull(cleared.leaderId)
        assertNull(departmentRepository.findById(department.id!!).orElseThrow().leaderId)
    }

    /**
     * 部门不存在、负责人不存在、负责人已删除或已停用时应拒绝修改
     */
    @Test
    fun updateLeaderRejectsInvalidTargets() {
        val department = createDepartment()
        val deletedDepartment = createDepartment().apply {
            deletedAt = LocalDateTime.now()
        }
        departmentRepository.saveAndFlush(deletedDepartment)

        val missingDepartmentError = assertFailsWith<BusinessException> {
            departmentService.updateLeader(UUID.randomUUID(), UpdateDeptLeaderRequest())
        }
        assertEquals(404, missingDepartmentError.code)
        assertEquals("部门不存在", missingDepartmentError.message)

        val deletedDepartmentError = assertFailsWith<BusinessException> {
            departmentService.updateLeader(deletedDepartment.id!!, UpdateDeptLeaderRequest())
        }
        assertEquals(404, deletedDepartmentError.code)
        assertEquals("部门不存在", deletedDepartmentError.message)

        val missingLeaderError = assertFailsWith<BusinessException> {
            departmentService.updateLeader(
                department.id!!,
                UpdateDeptLeaderRequest(leaderId = UUID.randomUUID())
            )
        }
        assertEquals(404, missingLeaderError.code)
        assertEquals("负责人不存在", missingLeaderError.message)

        val deletedUser = createUser(department).also { userId ->
            val user = userRepository.findById(userId).orElseThrow()
            user.deletedAt = LocalDateTime.now()
            userRepository.saveAndFlush(user)
        }
        val deletedLeaderError = assertFailsWith<BusinessException> {
            departmentService.updateLeader(
                department.id!!,
                UpdateDeptLeaderRequest(leaderId = deletedUser)
            )
        }
        assertEquals(404, deletedLeaderError.code)
        assertEquals("负责人不存在", deletedLeaderError.message)

        val disabledUser = createUser(department, status = UserStatus.DISABLED)
        val disabledLeaderError = assertFailsWith<BusinessException> {
            departmentService.updateLeader(
                department.id!!,
                UpdateDeptLeaderRequest(leaderId = disabledUser)
            )
        }
        assertEquals(400, disabledLeaderError.code)
        assertEquals("负责人已停用，不能设为部门负责人", disabledLeaderError.message)
    }

    /**
     * HTTP 接口应正确绑定请求体并返回更新后的负责人
     */
    @Test
    fun httpEndpointUpdatesLeader() {
        val department = createDepartment()
        val leader = createUser(department)

        mockMvc.perform(
            put("/api/department/{id}/leader", department.id!!)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"leaderId":"$leader"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.id").value(department.id.toString()))
            .andExpect(jsonPath("$.data.leaderId").value(leader.toString()))

        mockMvc.perform(
            put("/api/department/{id}/leader", department.id!!)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(200))

        assertNull(departmentRepository.findById(department.id!!).orElseThrow().leaderId)
    }

    /**
     * 创建测试部门
     */
    private fun createDepartment(): DepartmentEntity {
        val suffix = UUID.randomUUID().toString().take(8)
        return departmentRepository.saveAndFlush(
            DepartmentEntity(name = "leader-dept-$suffix")
        )
    }

    /**
     * 创建测试员工
     */
    private fun createUser(
        department: DepartmentEntity,
        status: UserStatus = UserStatus.ACTIVE
    ): UUID {
        val suffix = UUID.randomUUID().toString().take(8)
        val user = UserEntity(
            employeeNo = "L$suffix",
            username = "leader-$suffix",
            password = "test-password",
            realName = "负责人测试员工",
            status = status,
            department = department
        )
        return requireNotNull(userRepository.saveAndFlush(user).id)
    }

}
