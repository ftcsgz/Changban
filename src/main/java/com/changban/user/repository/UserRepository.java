package com.changban.user.repository;

import com.changban.user.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<User> findForUpdateById(Long id);

    Optional<User> findByUsername(String username);
    Optional<User> findByPhone(String phone);
    Optional<User> findByRecoveryEmail(String recoveryEmail);

    // The query must release its connection before the SSE response stays open.
    @Transactional(readOnly = true)
    @Query("select u.sessionVersion from User u where u.id = ?1")
    Optional<Long> sessionVersion(Long id);

    // A delayed heartbeat must never merge an old password or session version back into the account.
    @Transactional
    @Modifying
    @Query("update User u set u.lastActivityAt = ?2 where u.id = ?1")
    int recordActivity(Long id, LocalDateTime time);
}
