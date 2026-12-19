package com.br.common.test;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

/** MariaDB와 Kafka가 모두 필요한 서비스 통합 테스트의 진입점. */
@TestConfiguration(proxyBeanMethods = false)
@Import({MariaDBTestConfiguration.class, KafkaTestConfiguration.class})
public class TestcontainersConfiguration {
}
