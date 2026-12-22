package com.changban.safety.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 一键求助分级通知记录（演示环境为模拟送达，不接真实短信网关）。
 */
@Entity
@Data
@Table(name = "help_notification_log")
public class HelpNotificationLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "help_log_id", nullable = false)
    private Long helpLogId;

    @Column(name = "tier_index", nullable = false)
    private Integer tierIndex;

    @Column(name = "target_name", length = 64)
    private String targetName;

    @Column(name = "target_phone", length = 11)
    private String targetPhone;

    /** SIMULATED_SENT / FAILED */
    @Column(length = 32)
    private String status;

    @Column(length = 500)
    private String message;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
