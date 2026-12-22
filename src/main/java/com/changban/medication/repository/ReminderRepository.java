package com.changban.medication.repository;

import com.changban.medication.entity.Reminder;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import java.util.List;
import java.util.Optional;

public interface ReminderRepository extends JpaRepository<Reminder, Long> {
    List<Reminder> findByUserId(Long userId);
    List<Reminder> findByUserIdOrderByReminderTimeAscIdAsc(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Reminder> findForUpdateById(Long id);
}
