package com.changban.safety.repository;

import com.changban.safety.entity.HelpProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface HelpProgressRepository extends JpaRepository<HelpProgress, Long> {
    List<HelpProgress> findByHelpLogIdInOrderByIdAsc(List<Long> ids);
}
