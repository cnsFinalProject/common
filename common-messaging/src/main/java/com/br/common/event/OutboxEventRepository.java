package com.br.common.event;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    // 1초 배치에서 Outbox 안에서 PENDING인거 찾아야해서
    List<OutboxEvent> findByStatusOrderByIdAsc(OutboxEvent.Status status, Limit limit);

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update OutboxEvent e
               set e.status = com.br.common.event.OutboxEvent.Status.PUBLISHED, e.publishedAt = :now
             where e.id = :id and e.status = com.br.common.event.OutboxEvent.Status.PENDING
            """)
    int markPublished(long id, Instant now);

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update OutboxEvent e set e.attempts = e.attempts + 1, e.lastError = :error where e.id = :id")
    int markFailed(long id, String error);
}
