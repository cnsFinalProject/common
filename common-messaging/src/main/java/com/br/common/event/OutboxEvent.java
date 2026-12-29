package com.br.common.event;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tb_otbx_evt_t")
public class OutboxEvent {

    public enum Status {
        PENDING,
        PUBLISHED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "sn")
    private Long id;

    @Column(name = "evt_id", nullable = false, length = 36, columnDefinition = "char(36)")
    private String eventId;

    @Column(name = "evt_type_cd", nullable = false, length = 50)
    private String eventType;

    // Kafka 키. DB 표준 이름은 aggr_sn(BIGINT, 계약 ID · 회원 ID)이라 숫자로 저장하고 보낼 때 문자로 바꾼다
    @Column(name = "aggr_sn", nullable = false)
    private Long aggrSn;

    @Column(name = "telgm_cn", nullable = false, columnDefinition = "longtext")
    private String payload;

    @Column(name = "trc_id", length = 64)
    private String traceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "stts_cd", nullable = false, length = 20)
    private Status status;

    @Column(name = "rtry_cnt", nullable = false)
    private int attempts;

    @Column(name = "last_err_cn", length = 500)
    private String lastError;

    @Column(name = "crt_dt", nullable = false)
    private Instant createdAt;

    @Column(name = "pstg_dt")
    private Instant publishedAt;

    protected OutboxEvent() {
    }

    OutboxEvent(String eventType, String messageKey, String payload, String traceId) {
        this.eventId = UUID.randomUUID().toString();
        this.eventType = eventType;
        this.aggrSn = toAggrSn(messageKey);
        this.payload = payload;
        this.traceId = traceId;
        this.status = Status.PENDING;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getEventId() {
        return eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getMessageKey() {
        return String.valueOf(aggrSn);
    }

    private static Long toAggrSn(String messageKey) {
        try {
            return Long.valueOf(messageKey);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("messageKey는 계약 ID · 회원 ID 같은 숫자여야 한다: " + messageKey, e);
        }
    }

    public String getPayload() {
        return payload;
    }

    public String getTraceId() {
        return traceId;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
