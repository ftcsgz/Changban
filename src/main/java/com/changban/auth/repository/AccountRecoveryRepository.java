package com.changban.auth.repository;

import com.changban.auth.entity.AccountRecovery;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Optional;

public interface AccountRecoveryRepository extends JpaRepository<AccountRecovery, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AccountRecovery> findForUpdateBySlot(String slot);

    @Query("select a.userId from AccountRecovery a where a.proof = ?1 and a.purpose = ?2")
    Optional<Long> owner(String proof, String purpose);

    @Modifying
    @Query("delete from AccountRecovery a where a.userId = ?1")
    void invalidateAll(Long userId);

    @Modifying
    @Query("delete from AccountRecovery a where a.expiresAt <= ?1")
    void purge(LocalDateTime now);
}
