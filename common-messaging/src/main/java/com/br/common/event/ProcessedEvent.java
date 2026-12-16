package com.br.common.event;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

// inbox 테이블
@Entity
@Table(name = "tb_prcs_evt_l")
public class ProcessedEvent {

    @Id
    @Column(name = "evt_id", length = 36, columnDefinition = "char(36)")
    private String eventId;

    @Column(name = "evt_type_cd", nullable = false, length = 50)
    private String eventType;

    @Column(name = "prcs_dt", nullable = false)
    private Instant processedAt;

    protected ProcessedEvent() {
    }
}
