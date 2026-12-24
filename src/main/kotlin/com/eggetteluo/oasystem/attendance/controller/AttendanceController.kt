package com.eggetteluo.oasystem.attendance.controller

import com.eggetteluo.oasystem.attendance.dto.AdjustAttendanceRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceAdjustmentQueryRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceAdjustmentResponse
import com.eggetteluo.oasystem.attendance.dto.AttendanceHistoryQueryRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceMonthlyStatisticsQueryRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceMonthlyStatisticsResponse
import com.eggetteluo.oasystem.attendance.dto.AttendanceResponse
import com.eggetteluo.oasystem.attendance.service.AttendanceAdjustmentService
import com.eggetteluo.oasystem.attendance.service.AttendanceService
import com.eggetteluo.oasystem.common.response.ApiResponse
import com.eggetteluo.oasystem.common.response.PageResponse
import jakarta.validation.Valid
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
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
     *
     * 参数绑定到 AttendanceHistoryQueryRequest，日期范围、分页参数由 DTO 校验。
     */
    @GetMapping("/users/{userId}")
    @PreAuthorize("hasAuthority('attendance:read')")
    fun getUserAttendanceHistory(
        @PathVariable userId: UUID,
        @Valid @ModelAttribute request: AttendanceHistoryQueryRequest
    ): ApiResponse<PageResponse<AttendanceResponse>> {
        val result = attendanceService.getUserAttendanceHistory(
            userId = userId,
            request = request
        )
        return ApiResponse.success(result)
    }

    /**
     * 查询指定员工的月度考勤统计
     *
     * 参数绑定到 AttendanceMonthlyStatisticsQueryRequest，年份与月份由 DTO 校验。
     */
    @GetMapping("/users/{userId}/statistics")
    @PreAuthorize("hasAuthority('attendance:statistics')")
    fun getUserMonthlyStatistics(
        @PathVariable userId: UUID,
        @Valid @ModelAttribute request: AttendanceMonthlyStatisticsQueryRequest
    ): ApiResponse<AttendanceMonthlyStatisticsResponse> {
        val result = attendanceService.getUserMonthlyStatistics(
            userId = userId,
            year = request.year,
            month = request.month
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

    /**
     * 查询考勤调整记录详情
     */
    @GetMapping("/adjustments/{adjustmentId}")
    @PreAuthorize("hasAuthority('attendance:read')")
    fun getAdjustmentDetail(
        @PathVariable adjustmentId: UUID
    ): ApiResponse<AttendanceAdjustmentResponse> {
        val result = attendanceAdjustmentService.getAdjustmentDetail(adjustmentId)
        return ApiResponse.success(result)
    }

    /**
     * 分页查询考勤调整记录
     *
     * 所有筛选条件均可选，不传时查询全部记录；参数绑定到 AttendanceAdjustmentQueryRequest。
     */
    @GetMapping("/adjustments")
    @PreAuthorize("hasAuthority('attendance:read')")
    fun searchAdjustments(
        @Valid @ModelAttribute request: AttendanceAdjustmentQueryRequest
    ): ApiResponse<PageResponse<AttendanceAdjustmentResponse>> {
        val result = attendanceAdjustmentService.searchAdjustments(request)
        return ApiResponse.success(result)
    }
}
