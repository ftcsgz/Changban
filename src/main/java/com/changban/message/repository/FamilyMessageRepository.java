package com.changban.message.repository;

import com.changban.message.entity.FamilyMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FamilyMessageRepository extends JpaRepository<FamilyMessage, Long> {

    List<FamilyMessage> findTop50ByElderIdOrderByCreatedAtDesc(Long elderId);
}
