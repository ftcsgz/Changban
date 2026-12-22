package com.changban.health.repository;

import com.changban.health.entity.HealthRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface HealthRecordRepository extends JpaRepository<HealthRecord, Long> {
    List<HealthRecord> findByUserIdAndTypeAndRecordDateBetweenOrderByRecordDateAscIdAsc(
            Long userId, String type, LocalDate start, LocalDate end);

    Optional<HealthRecord> findFirstByUserIdOrderByRecordDateDescIdDesc(Long userId);

    Optional<HealthRecord> findFirstByUserIdAndTypeOrderByRecordDateDescIdDesc(Long userId, String type);

    boolean existsByUserIdAndTypeAndRecordDate(Long userId, String type, LocalDate recordDate);
}
