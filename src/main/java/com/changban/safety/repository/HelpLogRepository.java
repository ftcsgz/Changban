package com.changban.safety.repository;

import com.changban.safety.entity.HelpLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.List;

public interface HelpLogRepository extends JpaRepository<HelpLog, Long> {
    List<HelpLog> findByUserIdOrderByCreateTimeDesc(Long userId);
    List<HelpLog> findByUserIdAndStatusOrderByCreateTimeDesc(Long userId, String status);

    interface PendingCounts {
        long getPendingCount();
        long getUnclaimedCount();
        long getClaimedCount();
        long getContactedCount();
    }

    // Contact requires a claim. Releasing a request clears both fields together.
    String PENDING_COUNTS = """
            count(h.id) as pendingCount,
            count(h.id) - count(h.claimedBy) as unclaimedCount,
            count(h.claimedBy) - count(h.contactedAt) as claimedCount,
            count(h.contactedAt) as contactedCount
            """;

    @Query("select " + PENDING_COUNTS + " from HelpLog h where h.userId = :elderId and h.status = 'pending'")
    PendingCounts pendingCounts(Long elderId);

    interface FamilyHelp extends PendingCounts {
        Long getElderId();
        String getName();
        String getHandlerName();
    }

    // Include every bound parent in one query. Historical duplicate binds must not multiply the count.
    @Query("select u.id as elderId, u.name as name, " + PENDING_COUNTS + """
            , case when count(h.id) = 1 then max(handler.name) else null end as handlerName
            from User u left join HelpLog h on h.userId = u.id and h.status = 'pending'
            left join User handler on handler.id = h.claimedBy
            where u.role = 'ROLE_ELDER' and exists (
                select b.id from FamilyBind b where b.familyId = :familyId
                and b.elderId = u.id and b.status = 'BOUND')
            group by u.id, u.name order by min(h.createTime), u.id
            """)
    List<FamilyHelp> familyHelp(Long familyId);

    @Query("select h.userId from HelpLog h where h.id = :id")
    Optional<Long> owner(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<HelpLog> findForUpdateById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<HelpLog> findByUserIdAndClaimedByAndStatusOrderByIdAsc(Long userId, Long claimedBy, String status);
}
