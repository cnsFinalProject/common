package com.br.common.persistence;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/** spring.application.name(예: trade-service)을 {@link Auditor}의 SVC: 값으로 쓴다. */
@Configuration
public class AuditorConfig {

    AuditorConfig(@Value("${spring.application.name:}") String name) {
        // 이름이 없으면 비워 둔다. 같은 JVM에 먼저 뜬 다른 컨텍스트의 이름이 남지 않게 한다
        Auditor.setServiceName(name.isBlank() ? null : name);
    }
}
