package com.eggetteluo.oasystem.attendance.entity

import com.eggetteluo.oasystem.attendance.enums.CheckInStatus
import com.eggetteluo.oasystem.attendance.enums.CheckOutStatus
import com.eggetteluo.oasystem.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

@Entity
@Table(
    name = "att_attendance_record",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uk_att_attendance_record_user_date",
            columnNames = ["user_id", "attendance_date"]
        )
    ]
)
class AttendanceRecordEntity(

    /**
     * 员工ID
     */
    @Column(name = "user_id", nullable = false)
    var userId: UUID = UUID(0, 0),

    /**
     * 考勤日期
     */
    @Column(name = "attendance_date", nullable = false)
    var attendanceDate: LocalDate = LocalDate.now(),

    /**
     * 上班打卡时间
     *
     * 未打卡时为空，由每日结算任务将状态标记为缺卡。
     */
    @Column(name = "check_in_at")
    var checkInAt: LocalDateTime? = null,

    /**
     * 下班打卡时间
     *
     * 未打卡时为空，由每日结算任务将状态标记为缺卡。
     */
    @Column(name = "check_out_at")
    var checkOutAt: LocalDateTime? = null,

    /**
     * 上班考勤状态
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "check_in_status", length = 20)
    var checkInStatus: CheckInStatus? = null,

    /**
     * 下班考勤状态
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "check_out_status", length = 20)
    var checkOutStatus: CheckOutStatus? = null,

    /**
     * 迟到分钟数
     */
    @Column(name = "late_minutes", nullable = false)
    var lateMinutes: Int = 0,

    /**
     * 早退分钟数
     */
    @Column(name = "early_leave_minutes", nullable = false)
    var earlyLeaveMinutes: Int = 0

) : BaseEntity()