package com.changban.medication.repository;

import com.changban.medication.entity.ReminderConfirmation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface ReminderConfirmationRepository extends JpaRepository<ReminderConfirmation, Long> {
    List<ReminderConfirmation> findByUserIdAndConfirmedDateBetweenOrderByConfirmedAtDescIdDesc(
            Long userId, LocalDate start, LocalDate end);
}
