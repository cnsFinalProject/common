package com.br.common.test;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mariadb.MariaDBContainer;

/** DB를 사용하는 테스트에서 명시적으로 import한다. */
@TestConfiguration(proxyBeanMethods = false)
public class MariaDBTestConfiguration {

    @Bean
    @ServiceConnection
    MariaDBContainer commonMariaDbContainer() {
        return new MariaDBContainer("mariadb:11.4");
    }
}
