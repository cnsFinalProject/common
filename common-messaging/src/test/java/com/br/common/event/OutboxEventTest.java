package com.br.common.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class OutboxEventTest {

    @Test
    void 숫자_키는_그대로_Kafka_키가_된다() {
        OutboxEvent event = new OutboxEvent("disburse-requested", "42", "{}", null);

        assertThat(event.getMessageKey()).isEqualTo("42");
    }

    @Test
    void 숫자가_아닌_키는_받지_않는다() {
        assertThatThrownBy(() -> new OutboxEvent("disburse-requested", "contract-42", "{}", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("contract-42");
    }
}
