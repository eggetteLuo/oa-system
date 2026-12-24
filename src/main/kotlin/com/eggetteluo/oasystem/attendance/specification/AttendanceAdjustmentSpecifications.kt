package com.eggetteluo.oasystem.attendance.specification

import com.eggetteluo.oasystem.attendance.dto.AttendanceAdjustmentQueryRequest
import com.eggetteluo.oasystem.attendance.dto.AttendancePendingQueryRequest
import com.eggetteluo.oasystem.attendance.dto.AttendanceRequestQueryRequest
import com.eggetteluo.oasystem.attendance.entity.AttendanceAdjustmentEntity
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentScope
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentSource
import com.eggetteluo.oasystem.attendance.enums.AttendanceAdjustmentStatus
import jakarta.persistence.criteria.Predicate
import org.springframework.data.jpa.domain.Specification
import java.time.LocalDateTime
import java.util.*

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

    /**
     * 员工查询本人补卡申请
     *
     * 仅返回员工本人通过补卡申请入口提交的记录，支持按状态和考勤日期范围筛选。
     */
    fun myRequests(
        userId: UUID,
        request: AttendanceRequestQueryRequest
    ): Specification<AttendanceAdjustmentEntity> {
        return Specification { root, _, cb ->
            val predicates = mutableListOf<Predicate>()

            // 排除已软删除记录
            predicates += cb.isNull(
                root.get<LocalDateTime>("deletedAt")
            )

            // 仅本人提交的补卡申请
            predicates += cb.equal(
                root.get<UUID>("userId"),
                userId
            )

            predicates += cb.equal(
                root.get<AttendanceAdjustmentSource>("source"),
                AttendanceAdjustmentSource.EMPLOYEE_REQUEST
            )

            // 申请状态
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

            cb.and(*predicates.toTypedArray())
        }
    }

    /**
     * 查询待部门负责人初审的补卡申请
     *
     * @param applicantIds 当前用户作为部门负责人可见的申请人 ID 集合；空集合时返回空结果
     */
    fun pendingFirstReview(
        applicantIds: Collection<UUID>,
        request: AttendancePendingQueryRequest
    ): Specification<AttendanceAdjustmentEntity> {
        return Specification { root, _, cb ->
            val predicates = mutableListOf<Predicate>()

            // 排除已软删除记录
            predicates += cb.isNull(
                root.get<LocalDateTime>("deletedAt")
            )

            // 仅补卡申请且处于待初审状态
            predicates += cb.equal(
                root.get<AttendanceAdjustmentSource>("source"),
                AttendanceAdjustmentSource.EMPLOYEE_REQUEST
            )

            predicates += cb.equal(
                root.get<AttendanceAdjustmentStatus>("status"),
                AttendanceAdjustmentStatus.PENDING
            )

            // 部门负责人所负责部门的员工范围
            if (applicantIds.isEmpty()) {
                predicates += cb.disjunction()
            } else {
                predicates += root.get<UUID>("userId").`in`(applicantIds)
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

            cb.and(*predicates.toTypedArray())
        }
    }

    /**
     * 查询待 HR 终审的补卡申请
     */
    fun pendingFinalReview(
        request: AttendancePendingQueryRequest
    ): Specification<AttendanceAdjustmentEntity> {
        return Specification { root, _, cb ->
            val predicates = mutableListOf<Predicate>()

            // 排除已软删除记录
            predicates += cb.isNull(
                root.get<LocalDateTime>("deletedAt")
            )

            // 仅补卡申请且部门负责人初审已通过
            predicates += cb.equal(
                root.get<AttendanceAdjustmentSource>("source"),
                AttendanceAdjustmentSource.EMPLOYEE_REQUEST
            )

            predicates += cb.equal(
                root.get<AttendanceAdjustmentStatus>("status"),
                AttendanceAdjustmentStatus.PENDING_HR
            )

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

            cb.and(*predicates.toTypedArray())
        }
    }

}
