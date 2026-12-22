package com.changban.medication.entity;

import lombok.Data;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Data
@Table(name = "reminder")
public class Reminder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "medicine_name")
    private String medicineName;

    @Column(name = "reminder_time")
    private LocalTime reminderTime;

    @Column(name = "dosage")
    private String dosage;  // 剂量，如"1 片"

    /** 最近一次标记已服的日期；与当天相同时为「今日已服」 */
    @Column(name = "last_taken_date")
    private LocalDate lastTakenDate;
}
