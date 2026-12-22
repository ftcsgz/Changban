package com.changban.safety.repository;

import com.changban.safety.entity.HelpNotificationLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HelpNotificationLogRepository extends JpaRepository<HelpNotificationLog, Long> {
    List<HelpNotificationLog> findByHelpLogIdOrderByTierIndexAsc(Long helpLogId);
}
