package com.changban.safety.entity;

import lombok.Data;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 每日报平安记录
 */
@Entity
@Data
@Table(name = "daily_safe_log")
public class DailySafeLog {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "user_id")
    private Long userId;
    
    @Column(name = "log_date")
    private LocalDate logDate;
    
    @Column(name = "checkin_time")
    private LocalDateTime checkinTime;
    
    @Column(name = "type")
    private String type;  // MANUAL(手动), AUTO(自动 - 有健康数据)
    
    @Column(name = "status")
    private String status;  // COMPLETED, MISSED
    
    @Column(name = "create_time")
    private LocalDateTime createTime;
}
