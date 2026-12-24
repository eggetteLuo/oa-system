package com.eggetteluo.oasystem.attendance.repository

import com.eggetteluo.oasystem.attendance.entity.AttendanceAdjustmentEntity
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentStatus
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import java.time.LocalDate
import java.util.UUID

interface AttendanceAdjustmentRepository :
    JpaRepository<AttendanceAdjustmentEntity, UUID>,
    JpaSpecificationExecutor<AttendanceAdjustmentEntity> {

    /**
     * 查询指定员工的调整历史
     */
    fun findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(
        userId: UUID,
        pageable: Pageable
    ): Page<AttendanceAdjustmentEntity>

    /**
     * 查询指定员工某一天的调整记录
     */
    fun findAllByUserIdAndAttendanceDateAndDeletedAtIsNullOrderByCreatedAtDesc(
        userId: UUID,
        attendanceDate: LocalDate
    ): List<AttendanceAdjustmentEntity>

    /**
     * 查询指定考勤记录的调整历史
     */
    fun findAllByAttendanceRecordIdAndDeletedAtIsNullOrderByCreatedAtDesc(
        attendanceRecordId: UUID
    ): List<AttendanceAdjustmentEntity>

    /**
     * 查询待处理的调整申请
     */
    fun findAllByStatusAndDeletedAtIsNullOrderByCreatedAtAsc(
        status: AttendanceAdjustmentStatus,
        pageable: Pageable
    ): Page<AttendanceAdjustmentEntity>

    /**
     * 查询调整记录详情
     */
    fun findByIdAndDeletedAtIsNull(
        id: UUID
    ): AttendanceAdjustmentEntity?
}
