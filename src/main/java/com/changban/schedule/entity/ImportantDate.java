package com.changban.schedule.entity;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Data
@Table(name = "important_date")
public class ImportantDate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(name = "event_month", nullable = false)
    private Integer eventMonth;

    @Column(name = "event_day", nullable = false)
    private Integer eventDay;

    /** 为空：每年重复；有值：仅该公历日一次 */
    @Column(name = "event_year")
    private Integer eventYear;
}
