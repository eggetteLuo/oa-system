package com.eggetteluo.oasystem.attendance.specification

import com.eggetteluo.oasystem.attendance.dto.AttendanceAdjustmentQueryRequest
import com.eggetteluo.oasystem.attendance.entity.AttendanceAdjustmentEntity
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentScope
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentSource
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentStatus
import jakarta.persistence.criteria.Predicate
import org.springframework.data.jpa.domain.Specification
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

/**
 * 考勤调整记录查询条件构造器
 *
 * 根据查询 DTO 动态拼接 JPA Specification，所有条件均为可选。
 */
object AttendanceAdjustmentSpecifications {

    /**
     * 根据查询条件构造考勤调整记录查询 Specification
     */
    fun search(
        request: AttendanceAdjustmentQueryRequest
    ): Specification<AttendanceAdjustmentEntity> {
        return Specification { root, _, cb ->
            val predicates = mutableListOf<Predicate>()

            // 排除已软删除记录
            predicates += cb.isNull(
                root.get<LocalDateTime>("deletedAt")
            )

            // 员工 ID
            request.userId?.let {
                predicates += cb.equal(
                    root.get<UUID>("userId"),
                    it
                )
            }

            // 处理人 ID
            request.handledBy?.let {
                predicates += cb.equal(
                    root.get<UUID>("handledBy"),
                    it
                )
            }

            // 调整范围
            request.adjustmentScope?.let {
                predicates += cb.equal(
                    root.get<AttendanceAdjustmentScope>("adjustmentScope"),
                    it
                )
            }

            // 调整来源
            request.source?.let {
                predicates += cb.equal(
                    root.get<AttendanceAdjustmentSource>("source"),
                    it
                )
            }

            // 处理状态
            request.status?.let {
                predicates += cb.equal(
                    root.get<AttendanceAdjustmentStatus>("status"),
                    it
                )
            }

            // 考勤日期下限
            request.startDate?.let {
                predicates += cb.greaterThanOrEqualTo(
                    root.get("attendanceDate"),
                    it
                )
            }

            // 考勤日期上限
            request.endDate?.let {
                predicates += cb.lessThanOrEqualTo(
                    root.get("attendanceDate"),
                    it
                )
            }

            // 创建时间下限
            request.createdAtStart?.let {
                predicates += cb.greaterThanOrEqualTo(
                    root.get("createdAt"),
                    it
                )
            }

            // 创建时间上限
            request.createdAtEnd?.let {
                predicates += cb.lessThanOrEqualTo(
                    root.get("createdAt"),
                    it
                )
            }

            cb.and(*predicates.toTypedArray())
        }
    }

}
