package com.eggetteluo.oasystem.attendance.repository

import com.eggetteluo.oasystem.attendance.entity.AttendanceRecordEntity
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDate
import java.util.UUID

interface AttendanceRepository : JpaRepository<AttendanceRecordEntity, UUID> {

    /**
     * 查询员工指定日期的考勤记录
     */
    fun findByUserIdAndAttendanceDateAndDeletedAtIsNull(
        userId: UUID,
        attendanceDate: LocalDate
    ): AttendanceRecordEntity?

    /**
     * 查询当天考勤记录，并锁定数据库记录。
     *
     * 必须在事务中调用。
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT a
        FROM AttendanceRecordEntity a
        WHERE a.userId = :userId
          AND a.attendanceDate = :attendanceDate
          AND a.deletedAt IS NULL
        """
    )
    fun findForUpdate(
        @Param("userId") userId: UUID,
        @Param("attendanceDate") attendanceDate: LocalDate
    ): AttendanceRecordEntity?


    /**
     * 分页查询指定员工的全部考勤记录
     */
    fun findAllByUserIdAndDeletedAtIsNullOrderByAttendanceDateDesc(
        userId: UUID,
        pageable: Pageable
    ): Page<AttendanceRecordEntity>

    /**
     * 分页查询指定员工某个日期范围内的考勤记录
     */
    fun findAllByUserIdAndAttendanceDateBetweenAndDeletedAtIsNullOrderByAttendanceDateDesc(
        userId: UUID,
        startDate: LocalDate,
        endDate: LocalDate,
        pageable: Pageable
    ): Page<AttendanceRecordEntity>

    /**
     * 查询员工指定日期范围内的全部有效考勤记录
     */
    fun findAllByUserIdAndAttendanceDateBetweenAndDeletedAtIsNullOrderByAttendanceDateAsc(
        userId: UUID,
        startDate: LocalDate,
        endDate: LocalDate
    ): List<AttendanceRecordEntity>

    /**
     * 查询指定员工集合在某一天的有效考勤记录
     */
    fun findAllByUserIdInAndAttendanceDateAndDeletedAtIsNull(
        userIds: Collection<UUID>,
        attendanceDate: LocalDate
    ): List<AttendanceRecordEntity>

}