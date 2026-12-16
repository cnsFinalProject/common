package com.br.common.event;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {

    /**
     * 처음 받은 이벤트면 1, 이미 처리한 이벤트면 0.
     * existsById + save 조합이면 동시에 들어왔을때 existsById에서 동시성 발생.
     * 그래서 INSERT IGNORE로 쓴다.
     */
    @Modifying
    @Query(value = """
            insert ignore into processed_event (event_id, event_type, processed_at)
            values (:eventId, :eventType, utc_timestamp(6))
            """, nativeQuery = true)
    int insertIfAbsent(String eventId, String eventType);
}
