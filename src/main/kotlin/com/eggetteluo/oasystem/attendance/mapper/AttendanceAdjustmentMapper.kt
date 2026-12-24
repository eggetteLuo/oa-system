package com.eggetteluo.oasystem.attendance.mapper

import com.eggetteluo.oasystem.attendance.dto.AttendanceAdjustmentResponse
import com.eggetteluo.oasystem.attendance.entity.AttendanceAdjustmentEntity

/**
 * 考勤调整记录响应转换器
 */
object AttendanceAdjustmentMapper {

    /**
     * Entity 转 Response
     */
    fun toResponse(
        adjustment: AttendanceAdjustmentEntity
    ): AttendanceAdjustmentResponse {
        return AttendanceAdjustmentResponse(
            id = adjustment.id!!,
            attendanceRecordId = adjustment.attendanceRecordId,
            userId = adjustment.userId,
            attendanceDate = adjustment.attendanceDate,
            adjustmentScope = adjustment.adjustmentScope,
            source = adjustment.source,
            status = adjustment.status,
            beforeCheckInAt = adjustment.beforeCheckInAt,
            beforeCheckOutAt = adjustment.beforeCheckOutAt,
            afterCheckInAt = adjustment.afterCheckInAt,
            afterCheckOutAt = adjustment.afterCheckOutAt,
            reason = adjustment.reason,
            initiatorId = adjustment.initiatorId,
            firstReviewerId = adjustment.firstReviewerId,
            firstReviewedAt = adjustment.firstReviewedAt,
            handledBy = adjustment.handledBy,
            handledAt = adjustment.handledAt,
            rejectReason = adjustment.rejectReason,
            createdAt = adjustment.createdAt
        )
    }

}
