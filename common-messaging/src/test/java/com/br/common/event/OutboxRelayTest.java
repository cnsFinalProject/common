package com.br.common.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;

class OutboxRelayTest {

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    private final OutboxEventRepository repository = mock(OutboxEventRepository.class);
    private final OutboxRelay relay = new OutboxRelay(repository, kafka, 100, 1000);

    @Test
    void 중간에_실패하면_그_뒤는_보내지_않는다() {
        List<OutboxEvent> pending = List.of(event(1L, "k1"), event(2L, "k2"), event(3L, "k3"));
        when(repository.findByStatusOrderByIdAsc(eq(OutboxEvent.Status.PENDING), any())).thenReturn(pending);
        when(kafka.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(null))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker down")));

        assertThat(relay.publishPending()).isEqualTo(1);

        verify(kafka, times(2)).send(any(ProducerRecord.class));
        verify(repository).markPublished(eq(1L), any());
        verify(repository).markFailed(eq(2L), anyString());
        verify(repository, never()).markPublished(eq(3L), any());
    }

    @Test
    void 밤에_생긴_이벤트를_다음_날_보내도_생긴_시각을_싣는다() {
        Instant night = Instant.parse("2026-12-28T14:00:00Z"); // 한국 시각 밤 11시
        OutboxEvent event = event(1L, "7");
        when(event.getCreatedAt()).thenReturn(night);
        when(repository.findByStatusOrderByIdAsc(eq(OutboxEvent.Status.PENDING), any())).thenReturn(List.of(event));
        when(kafka.send(any(ProducerRecord.class))).thenReturn(CompletableFuture.completedFuture(null));

        assertThat(relay.publishPending()).isEqualTo(1);

        ArgumentCaptor<ProducerRecord<String, String>> sent = ArgumentCaptor.captor();
        verify(kafka).send(sent.capture());
        assertThat(sent.getValue().timestamp()).isEqualTo(night.toEpochMilli());
        assertThat(sent.getValue().partition()).isNull();
        assertThat(sent.getValue().key()).isEqualTo("7");
    }

    private static OutboxEvent event(long id, String key) {
        OutboxEvent event = mock(OutboxEvent.class);
        when(event.getId()).thenReturn(id);
        when(event.getEventType()).thenReturn("disburse-requested");
        when(event.getMessageKey()).thenReturn(key);
        when(event.getPayload()).thenReturn("{}");
        when(event.getEventId()).thenReturn("evt-" + id);
        when(event.getCreatedAt()).thenReturn(Instant.EPOCH);
        return event;
    }
}
