package com.eggetteluo.oasystem.attendance.controller

import com.eggetteluo.oasystem.attendance.dto.AdjustAttendanceRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceAdjustmentResponse
import com.eggetteluo.oasystem.attendance.dto.AttendanceMonthlyStatisticsResponse
import com.eggetteluo.oasystem.attendance.dto.AttendanceResponse
import com.eggetteluo.oasystem.attendance.service.AttendanceAdjustmentService
import com.eggetteluo.oasystem.attendance.service.AttendanceService
import com.eggetteluo.oasystem.common.response.ApiResponse
import com.eggetteluo.oasystem.common.response.PageResponse
import jakarta.validation.Valid
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate
import java.util.UUID

@RestController
@RequestMapping("/api/attendance")
class AttendanceController(
    private val attendanceService: AttendanceService,
    private val attendanceAdjustmentService: AttendanceAdjustmentService
) {

    /**
     * 上班打卡
     */
    @PostMapping("/check-in")
    @PreAuthorize("hasAuthority('attendance:check-in')")
    fun checkIn(): ApiResponse<AttendanceResponse> {
        val result = attendanceService.checkIn()
        return ApiResponse.success(result)
    }

    /**
     * 下班打卡
     */
    @PostMapping("/check-out")
    @PreAuthorize("hasAuthority('attendance:check-out')")
    fun checkOut(): ApiResponse<AttendanceResponse> {
        val result = attendanceService.checkOut()
        return ApiResponse.success(result)
    }

    /**
     * 查询今日考勤
     */
    @GetMapping("/today")
    @PreAuthorize("hasAuthority('attendance:read:self')")
    fun getTodayAttendance(): ApiResponse<AttendanceResponse?> {
        val result = attendanceService.getTodayAttendance()
        return ApiResponse.success(result)
    }

    /**
     * 分页查询指定用户的考勤记录
     */
    @GetMapping("/users/{userId}")
    @PreAuthorize("hasAuthority('attendance:read')")
    fun getUserAttendanceHistory(
        @PathVariable userId: UUID,
        @RequestParam(required = false)
        startDate: LocalDate?,
        @RequestParam(required = false)
        endDate: LocalDate?,
        @RequestParam(defaultValue = "0")
        page: Int,
        @RequestParam(defaultValue = "10")
        size: Int
    ): ApiResponse<PageResponse<AttendanceResponse>> {
        val result = attendanceService.getUserAttendanceHistory(
            userId = userId,
            startDate = startDate,
            endDate = endDate,
            page = page,
            size = size
        )
        return ApiResponse.success(result)
    }

    /**
     * 查询指定员工的月度考勤统计
     */
    @GetMapping("/users/{userId}/statistics")
    @PreAuthorize("hasAuthority('attendance:statistics')")
    fun getUserMonthlyStatistics(
        @PathVariable userId: UUID,
        @RequestParam year: Int,
        @RequestParam month: Int
    ): ApiResponse<AttendanceMonthlyStatisticsResponse> {
        val result = attendanceService.getUserMonthlyStatistics(
            userId = userId,
            year = year,
            month = month
        )
        return ApiResponse.success(result)
    }

    /**
     * HR 手动修改指定员工某一天的考勤
     *
     * 修改立即生效，不经过审批流程，并生成调整记录留痕。
     */
    @PostMapping("/users/{userId}/adjustments")
    @PreAuthorize("hasAuthority('attendance:adjust')")
    fun adjustUserAttendance(
        @PathVariable userId: UUID,
        @Valid @RequestBody request: AdjustAttendanceRequest
    ): ApiResponse<AttendanceAdjustmentResponse> {
        val result = attendanceAdjustmentService.hrAdjust(
            userId = userId,
            request = request
        )
        return ApiResponse.success(result)
    }
}
