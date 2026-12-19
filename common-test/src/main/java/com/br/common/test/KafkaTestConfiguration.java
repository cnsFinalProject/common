package com.br.common.test;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.kafka.KafkaContainer;

/** Kafka를 사용하는 테스트에서만 import한다. admin의 DB 테스트에는 필요하지 않다. */
@TestConfiguration(proxyBeanMethods = false)
public class KafkaTestConfiguration {

    @Bean
    @ServiceConnection
    KafkaContainer commonKafkaContainer() {
        return new KafkaContainer("apache/kafka:4.4.0");
    }
}
