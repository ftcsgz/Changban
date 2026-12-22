package com.changban.medication.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
@Table(name = "reminder_confirmation", uniqueConstraints =
        @UniqueConstraint(columnNames = {"reminder_id", "confirmed_date"}))
public class ReminderConfirmation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "reminder_id", nullable = false)
    private Long reminderId;

    @Column(name = "confirmed_by", nullable = false)
    private Long confirmedBy;

    @Column(name = "confirmed_date", nullable = false)
    private LocalDate confirmedDate;

    @Column(name = "confirmed_at", nullable = false)
    private LocalDateTime confirmedAt;

    @Column(name = "medicine_name")
    private String medicineName;

    @Column(name = "reminder_time")
    private LocalTime reminderTime;

    private String dosage;

    public ReminderConfirmation(Reminder reminder, Long actorId, LocalDateTime at) {
        userId = reminder.getUserId();
        reminderId = reminder.getId();
        confirmedBy = actorId;
        confirmedDate = at.toLocalDate();
        confirmedAt = at;
        medicineName = reminder.getMedicineName();
        reminderTime = reminder.getReminderTime();
        dosage = reminder.getDosage();
    }
}
