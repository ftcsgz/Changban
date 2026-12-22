package com.changban.health.repository;

import com.changban.health.entity.BpRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface BpRecordRepository extends JpaRepository<BpRecord, Long> {
    List<BpRecord> findByUserIdOrderByRecordDateDesc(Long userId);
}
