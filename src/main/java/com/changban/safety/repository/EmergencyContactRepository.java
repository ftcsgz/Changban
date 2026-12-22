package com.changban.safety.repository;

import com.changban.safety.entity.EmergencyContact;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EmergencyContactRepository extends JpaRepository<EmergencyContact, Long> {
    List<EmergencyContact> findByElderUserIdOrderByPriorityOrderAsc(Long elderUserId);

    long countByElderUserId(Long elderUserId);
}
