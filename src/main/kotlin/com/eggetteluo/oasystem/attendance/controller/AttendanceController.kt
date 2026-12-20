package com.eggetteluo.oasystem.attendance.controller

import com.eggetteluo.oasystem.attendance.dto.AttendanceResponse
import com.eggetteluo.oasystem.attendance.service.AttendanceService
import com.eggetteluo.oasystem.common.response.ApiResponse
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/attendance")
class AttendanceController(
    private val attendanceService: AttendanceService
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
}
