package com.eggetteluo.oasystem.attendance.controller

import com.eggetteluo.oasystem.attendance.dto.AdjustAttendanceRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceAdjustmentQueryRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceAdjustmentResponse
import com.eggetteluo.oasystem.attendance.dto.AttendanceHistoryQueryRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceMonthlyStatisticsQueryRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceMonthlyStatisticsResponse
import com.eggetteluo.oasystem.attendance.dto.AttendancePendingQueryRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceRequestQueryRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceResponse
import com.eggetteluo.oasystem.attendance.dto.ReviewAttendanceRequest
import com.eggetteluo.oasystem.attendance.dto.SubmitAttendanceRequest
import com.eggetteluo.oasystem.attendance.service.AttendanceAdjustmentService
import com.eggetteluo.oasystem.attendance.service.AttendanceRequestService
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
    private val attendanceAdjustmentService: AttendanceAdjustmentService,
    private val attendanceRequestService: AttendanceRequestService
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

    /**
     * 员工提交补卡申请
     */
    @PostMapping("/requests")
    @PreAuthorize("hasAuthority('attendance:request:create')")
    fun submitRequest(
        @Valid @RequestBody request: SubmitAttendanceRequest
    ): ApiResponse<AttendanceAdjustmentResponse> {
        val result = attendanceRequestService.submit(request)
        return ApiResponse.success(result)
    }

    /**
     * 查询本人补卡申请列表
     */
    @GetMapping("/requests/my")
    @PreAuthorize("hasAuthority('attendance:request:read:self')")
    fun getMyRequests(
        @Valid @ModelAttribute request: AttendanceRequestQueryRequest
    ): ApiResponse<PageResponse<AttendanceAdjustmentResponse>> {
        val result = attendanceRequestService.getMyRequests(request)
        return ApiResponse.success(result)
    }

    /**
     * 查询本人补卡申请详情
     */
    @GetMapping("/requests/{requestId}")
    @PreAuthorize("hasAuthority('attendance:request:read:self')")
    fun getMyRequestDetail(
        @PathVariable requestId: UUID
    ): ApiResponse<AttendanceAdjustmentResponse> {
        val result = attendanceRequestService.getMyRequestDetail(requestId)
        return ApiResponse.success(result)
    }

    /**
     * 撤销本人待审批的补卡申请
     */
    @PostMapping("/requests/{requestId}/cancel")
    @PreAuthorize("hasAuthority('attendance:request:cancel')")
    fun cancelRequest(
        @PathVariable requestId: UUID
    ): ApiResponse<AttendanceAdjustmentResponse> {
        val result = attendanceRequestService.cancel(requestId)
        return ApiResponse.success(result)
    }

    /**
     * 分页查询待部门负责人初审的补卡申请
     */
    @GetMapping("/requests/pending/manager")
    @PreAuthorize("hasAuthority('attendance:request:review')")
    fun getPendingManagerRequests(
        @Valid @ModelAttribute request: AttendancePendingQueryRequest
    ): ApiResponse<PageResponse<AttendanceAdjustmentResponse>> {
        val result = attendanceRequestService.getPendingManagerRequests(request)
        return ApiResponse.success(result)
    }

    /**
     * 部门负责人初审补卡申请
     */
    @PostMapping("/requests/{requestId}/manager-review")
    @PreAuthorize("hasAuthority('attendance:request:review')")
    fun managerReview(
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: ReviewAttendanceRequest
    ): ApiResponse<AttendanceAdjustmentResponse> {
        val result = attendanceRequestService.managerReview(requestId, request)
        return ApiResponse.success(result)
    }

    /**
     * 分页查询待 HR 终审的补卡申请
     */
    @GetMapping("/requests/pending/hr")
    @PreAuthorize("hasAuthority('attendance:request:approve')")
    fun getPendingHrRequests(
        @Valid @ModelAttribute request: AttendancePendingQueryRequest
    ): ApiResponse<PageResponse<AttendanceAdjustmentResponse>> {
        val result = attendanceRequestService.getPendingHrRequests(request)
        return ApiResponse.success(result)
    }

    /**
     * HR 终审补卡申请
     */
    @PostMapping("/requests/{requestId}/hr-review")
    @PreAuthorize("hasAuthority('attendance:request:approve')")
    fun hrReview(
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: ReviewAttendanceRequest
    ): ApiResponse<AttendanceAdjustmentResponse> {
        val result = attendanceRequestService.hrReview(requestId, request)
        return ApiResponse.success(result)
    }
}
