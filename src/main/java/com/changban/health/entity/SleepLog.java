package com.changban.health.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Data
@Table(name = "sleep_log", uniqueConstraints = @UniqueConstraint(columnNames = { "user_id", "log_date" }))
public class SleepLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "log_date", nullable = false)
    private LocalDate logDate;

    /** 睡眠时长（分钟） */
    @Column(name = "sleep_minutes", nullable = false)
    private Integer sleepMinutes;

    /** 自评 1–5，可为空 */
    @Column(name = "quality")
    private Integer quality;

    /** 夜间易醒次数 */
    @Column(name = "wake_times")
    private Integer wakeTimes;

    @Column(length = 200)
    private String note;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
