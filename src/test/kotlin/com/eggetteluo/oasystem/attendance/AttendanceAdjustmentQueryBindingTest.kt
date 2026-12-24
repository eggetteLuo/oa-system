package com.eggetteluo.oasystem.attendance

import com.eggetteluo.oasystem.attendance.controller.AttendanceController
import com.eggetteluo.oasystem.attendance.service.AttendanceAdjustmentService
import com.eggetteluo.oasystem.attendance.service.AttendanceRequestService
import com.eggetteluo.oasystem.attendance.service.AttendanceService
import com.eggetteluo.oasystem.common.exception.GlobalExceptionHandler
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders

/**
 * 考勤调整记录查询接口参数绑定测试
 */
@SpringBootTest
class AttendanceAdjustmentQueryBindingTest {

    @Autowired
    private lateinit var attendanceService: AttendanceService

    @Autowired
    private lateinit var attendanceAdjustmentService: AttendanceAdjustmentService

    @Autowired
    private lateinit var attendanceRequestService: AttendanceRequestService

    private lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setUp() {
        // 直接创建未经过方法安全代理的 Controller，只验证参数绑定与校验
        val controller = AttendanceController(
            attendanceService = attendanceService,
            attendanceAdjustmentService = attendanceAdjustmentService,
            attendanceRequestService = attendanceRequestService
        )

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(GlobalExceptionHandler())
            .build()
    }

    /**
     * 查询参数应能绑定到查询 DTO，未传的分页参数使用默认值
     */
    @Test
    fun bindsQueryParamsToRequestDto() {
        mockMvc.perform(
            get("/api/attendance/adjustments")
                .param("adjustmentScope", "CHECK_IN")
                .param("source", "HR_MANUAL")
                .param("status", "APPROVED")
                .param("startDate", "2026-12-01")
                .param("endDate", "2026-12-31")
                .param("createdAtStart", "2026-12-24T00:00:00")
                .param("createdAtEnd", "2026-12-24T23:59:59")
                .param("page", "0")
                .param("size", "20")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.page").value(0))
            .andExpect(jsonPath("$.data.size").value(20))
    }

    /**
     * 不传任何筛选参数和分页参数时应使用默认值查询
     */
    @Test
    fun usesDefaultPagingWhenParamsAbsent() {
        mockMvc.perform(get("/api/attendance/adjustments"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.page").value(0))
            .andExpect(jsonPath("$.data.size").value(10))
    }

    /**
     * 非法分页参数应被 DTO 校验拦截并返回统一错误响应
     */
    @Test
    fun rejectsInvalidPagingParams() {
        mockMvc.perform(
            get("/api/attendance/adjustments")
                .param("page", "-1")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(400))
            .andExpect(jsonPath("$.message").value("页码不能小于 0"))

        mockMvc.perform(
            get("/api/attendance/adjustments")
                .param("size", "101")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(400))
            .andExpect(jsonPath("$.message").value("每页记录数不能超过 100"))

        mockMvc.perform(
            get("/api/attendance/adjustments")
                .param("size", "0")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(400))
            .andExpect(jsonPath("$.message").value("每页记录数不能小于 1"))
    }

    /**
     * 非法时间范围应被 DTO 校验拦截
     */
    @Test
    fun rejectsInvalidDateRange() {
        mockMvc.perform(
            get("/api/attendance/adjustments")
                .param("startDate", "2026-12-23")
                .param("endDate", "2026-12-22")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(400))
            .andExpect(jsonPath("$.message").value("开始日期不能晚于结束日期"))

        mockMvc.perform(
            get("/api/attendance/adjustments")
                .param("createdAtStart", "2026-12-24T12:00:00")
                .param("createdAtEnd", "2026-12-24T10:00:00")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.code").value(400))
            .andExpect(jsonPath("$.message").value("创建开始时间不能晚于结束时间"))
    }

}
