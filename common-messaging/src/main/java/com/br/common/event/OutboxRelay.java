package com.br.common.event;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * outbox 표(tb_otbx_evt_t)의 PENDING 줄을 sn 순서로 Kafka에 내보낸다.
 * ShedLock으로 여러 Pod 중 하나만 돌고, 한 건이라도 실패하면 그 뒤는 다음 차례로 미뤄 순서를 지킨다.
 * 보낸 뒤 PUBLISHED로 바꾸기 전에 죽으면 같은 이벤트가 한 번 더 나갈 수 있다. 받는 쪽은 tb_prcs_evt_l로 거른다.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int STUCK_ALERT_ATTEMPTS = 10;

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final int batchSize;
    private final long sendTimeoutMs;

    public OutboxRelay(OutboxEventRepository repository,
                       KafkaTemplate<String, String> kafkaTemplate,
                       @Value("${br.outbox.batch-size:100}") int batchSize,
                       @Value("${br.outbox.send-timeout-ms:5000}") long sendTimeoutMs) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.batchSize = batchSize;
        this.sendTimeoutMs = sendTimeoutMs;
    }

    @Scheduled(fixedDelayString = "${br.outbox.relay-delay-ms:1000}") // relay()가 완전히 끝난 뒤 1초 후
    @SchedulerLock(name = "outbox-relay") // 기본 PT10M: batch 100건 × 5초 제한(최대 500초)보다 길어야 두 Pod가 겹치지 않는다
    public void relay() {
        publishPending();
    }

    /** 내보낸 건수를 돌려준다. 테스트에서는 이 메서드를 바로 부른다. */
    public int publishPending() {
        // 카프카에 안보낸 애들 날짜 오름차순해서
        List<OutboxEvent> pending = repository.findByStatusOrderByIdAsc(OutboxEvent.Status.PENDING, Limit.of(batchSize));
        int sent = 0;
        for (OutboxEvent event : pending) {
            try {
                kafkaTemplate.send(toRecord(event)).get(sendTimeoutMs, TimeUnit.MILLISECONDS);
            } catch (Exception e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                int attempts = event.getAttempts() + 1;
                // 실패한 줄 뒤는 모두 멈춰 있으므로, 계속 막히면 error로 올려 알람이 걸리게 한다
                log.atLevel(attempts >= STUCK_ALERT_ATTEMPTS ? Level.ERROR : Level.WARN).setCause(e)
                        .log("outbox 발행 실패 id={} type={} attempts={}", event.getId(), event.getEventType(), attempts);
                repository.markFailed(event.getId(), truncate(e.toString()));
                break;
            }
            repository.markPublished(event.getId(), Instant.now());
            sent++;
        }
        return sent;
    }

    private static ProducerRecord<String, String> toRecord(OutboxEvent event) {
        ProducerRecord<String, String> record =
                // 토픽, 파티션(키로 정함), 시각, key, value. 발행이 늦어져도 받는 쪽이 이벤트가 생긴 시각을 알 수 있게 싣는다
                new ProducerRecord<>(event.getEventType(), null, event.getCreatedAt().toEpochMilli(),
                        event.getMessageKey(), event.getPayload());
        record.headers().add(EventHeaders.EVENT_ID, event.getEventId().getBytes(StandardCharsets.UTF_8));
        if (event.getTraceId() != null) {
            record.headers().add(EventHeaders.TRACE_ID, event.getTraceId().getBytes(StandardCharsets.UTF_8));
        }
        return record;
    }

    private static String truncate(String text) {
        return text.length() <= 500 ? text : text.substring(0, 500);
    }
}
