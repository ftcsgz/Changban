package com.changban.health.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Data
@Table(name = "health_record")
public class HealthRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "record_date")
    private LocalDate recordDate;

    private String type;      // 'BP', 'GLUCOSE', 'HEART_RATE'

    // 血压专用字段
    private Integer systolic;
    private Integer diastolic;

    // 血糖/心率专用字段
    private BigDecimal value;
    private String unit;      // 如 'mmol/L', 'bpm'
}
