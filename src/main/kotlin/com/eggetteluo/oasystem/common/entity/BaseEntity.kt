package com.eggetteluo.oasystem.common.entity

import jakarta.persistence.Column
import jakarta.persistence.EntityListeners
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.MappedSuperclass
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.LocalDateTime
import java.util.UUID

/**
 * 实体基类
 *
 * 用 @MappedSuperclass 声明，本身不生成数据表，
 * 但这里定义的字段会被所有子类继承并映射到各自的表中。
 */
@MappedSuperclass
@EntityListeners(AuditingEntityListener::class)
abstract class BaseEntity {

    /**
     * 主键，UUID 自动生成
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    var id: UUID? = null

    /**
     * 创建时间，插入时自动写入
     */
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    var createdAt: LocalDateTime? = null

    /**
     * 更新时间，每次保存时自动更新
     */
    @UpdateTimestamp
    @Column(nullable = false)
    var updatedAt: LocalDateTime? = null

    /**
     * 软删除标记
     *
     * 为 null 表示未删除，有值表示删除时间。
     */
    @Column(name = "deleted_at")
    var deletedAt: LocalDateTime? = null

}
