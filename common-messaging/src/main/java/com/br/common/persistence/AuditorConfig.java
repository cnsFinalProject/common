package com.br.common.persistence;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/** spring.application.name(예: trade-service)을 {@link Auditor}의 SVC: 값으로 쓴다. */
@Configuration
public class AuditorConfig {

    AuditorConfig(@Value("${spring.application.name:}") String name) {
        if (!name.isBlank()) {
            Auditor.setServiceName(name);
        }
    }
}
