package com.eggetteluo.oasystem.attendance.repository

import com.eggetteluo.oasystem.attendance.entity.AttendanceAdjustmentEntity
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentSource
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentStatus
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDate
import java.util.*

interface AttendanceAdjustmentRepository :
    JpaRepository<AttendanceAdjustmentEntity, UUID>,
    JpaSpecificationExecutor<AttendanceAdjustmentEntity> {

    /**
     * 查询指定员工某一天的调整记录
     */
    fun findAllByUserIdAndAttendanceDateAndDeletedAtIsNullOrderByCreatedAtDesc(
        userId: UUID,
        attendanceDate: LocalDate
    ): List<AttendanceAdjustmentEntity>

    /**
     * 判断指定员工某一天是否已有进行中的调整申请
     */
    fun existsByUserIdAndAttendanceDateAndSourceAndStatusInAndDeletedAtIsNull(
        userId: UUID,
        attendanceDate: LocalDate,
        source: AttendanceAdjustmentSource,
        statuses: Collection<AttendanceAdjustmentStatus>
    ): Boolean

    /**
     * 查询调整记录详情
     */
    fun findByIdAndDeletedAtIsNull(
        id: UUID
    ): AttendanceAdjustmentEntity?

    /**
     * 加锁查询调整记录详情，用于撤销与审批状态流转
     *
     * 必须在事务中调用。
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT a
        FROM AttendanceAdjustmentEntity a
        WHERE a.id = :id
          AND a.deletedAt IS NULL
        """
    )
    fun findByIdAndDeletedAtIsNullForUpdate(
        @Param("id") id: UUID
    ): AttendanceAdjustmentEntity?
}
