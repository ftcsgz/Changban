package com.changban.family.repository;

import com.changban.family.entity.FamilyBind;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import java.util.List;
import java.util.Optional;

public interface FamilyBindRepository extends JpaRepository<FamilyBind, Long> {
    // Handling and withdrawal compete for the same pending request.
    @Override
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<FamilyBind> findById(Long id);

    List<FamilyBind> findByElderIdAndStatus(Long elderId, String status);
    List<FamilyBind> findByElderIdAndInitiatorRoleAndStatus(Long elderId, String initiatorRole, String status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<FamilyBind> findByFamilyIdAndElderIdAndStatusIn(Long familyId, Long elderId, List<String> statuses);
    List<FamilyBind> findByFamilyIdAndStatus(Long familyId, String status);
    List<FamilyBind> findByFamilyIdAndInitiatorRoleAndStatus(Long familyId, String initiatorRole, String status);
    boolean existsByFamilyIdAndElderIdAndStatus(Long familyId, Long elderId, String status);
}
