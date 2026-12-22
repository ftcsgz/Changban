package com.changban.notification.repository;

import com.changban.notification.entity.InboxEntry;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface InboxRepository extends JpaRepository<InboxEntry, Long> {
    // Scope care receipts to the original binding. A later rebind never reopens an old inbox.
    String VISIBLE = """
            i.recipientId = :recipient and (i.bindingId is null or exists (
                select b.id from FamilyBind b where b.id = i.bindingId and b.status = 'BOUND'
                and b.elderId = i.elderId and (b.familyId = :recipient or b.elderId = :recipient)))
            """;

    @Query("select i from InboxEntry i where " + VISIBLE + """
            and (:beforeId is null or i.id < :beforeId)
            and (:elder is null or i.elderId = :elder)
            and (:category is null or i.category = :category)
            and (:unread = false or i.readAt is null) order by i.id desc
            """)
    List<InboxEntry> entries(Long recipient, Long beforeId, Long elder, String category, boolean unread,
                             Pageable page);

    @Query("select count(i) from InboxEntry i where " + VISIBLE + " and i.readAt is null")
    long unreadCount(Long recipient);

    @Query("select max(i.id) from InboxEntry i where " + VISIBLE)
    Long newestId(Long recipient);

    @Query("select count(i) from InboxEntry i where " + VISIBLE + " and i.id = :id")
    long visibleById(Long recipient, Long id);

    @Modifying
    @Query("update InboxEntry i set i.readAt = :now where " + VISIBLE +
            " and i.readAt is null and i.id <= :through and (:single = false or i.id = :through)")
    int markRead(Long recipient, Long through, boolean single, LocalDateTime now);

    boolean existsByRecipientIdAndEventKey(Long recipientId, String eventKey);
}
