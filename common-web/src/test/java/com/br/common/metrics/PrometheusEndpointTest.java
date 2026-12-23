package com.br.common.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * common-web을 받은 서비스가 지표를 내보내는지 실제로 띄워 확인한다.
 * {@code @SpringBootTest}는 Prometheus로 내보내기를 끄므로 쓰지 않는다.
 */
class PrometheusEndpointTest {

    private static final String OPEN = "--management.endpoints.web.exposure.include=health,prometheus";

    private static final String[] OTHERS = {"env", "metrics", "beans", "configprops", "loggers"};

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    @DisplayName("주소를 열면 요청 수, 응답 시간, 메모리 지표가 나온다")
    void exposesMetrics() throws Exception {
        try (ConfigurableApplicationContext app = start(OPEN)) {
            get(app, "/sample/contracts/987654321?memberId=123456789");

            HttpResponse<String> response = get(app, "/actuator/prometheus");

            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body())
                    .contains("http_server_requests_seconds_count{")
                    .contains("http_server_requests_seconds_sum{")
                    .contains("jvm_memory_used_bytes{");
        }
    }

    @Test
    @DisplayName("이름표에는 주소 틀만 있고 실제 번호와 없는 주소의 원문은 없다")
    void hidesRawUri() throws Exception {
        try (ConfigurableApplicationContext app = start(OPEN)) {
            assertThat(get(app, "/sample/contracts/987654321?memberId=123456789").statusCode()).isEqualTo(200);
            assertThat(get(app, "/missing/555666777").statusCode()).isEqualTo(404);

            String body = get(app, "/actuator/prometheus").body();

            assertThat(body)
                    .contains("uri=\"/sample/contracts/{contractId}\"")
                    .doesNotContain("987654321", "123456789", "555666777");
        }
    }

    @Test
    @DisplayName("설정이 없으면 상태 확인만 열려 있다")
    void closedByDefault() throws Exception {
        try (ConfigurableApplicationContext app = start()) {
            assertThat(get(app, "/actuator/health").statusCode()).isEqualTo(200);
            assertThat(get(app, "/actuator/prometheus").statusCode()).isEqualTo(404);
            assertOthersClosed(app);
        }
    }

    @Test
    @DisplayName("지표를 열어도 다른 Actuator 주소는 열리지 않는다")
    void keepsOthersClosed() throws Exception {
        try (ConfigurableApplicationContext app = start(OPEN)) {
            assertOthersClosed(app);
        }
    }

    private void assertOthersClosed(ConfigurableApplicationContext app) throws Exception {
        for (String id : OTHERS) {
            assertThat(get(app, "/actuator/" + id).statusCode()).as(id).isEqualTo(404);
        }
    }

    /** 빌드하는 컴퓨터의 환경 변수와 JVM 속성은 빼고, 넘긴 인자와 common의 설정만으로 띄운다. */
    private static ConfigurableApplicationContext start(String... args) {
        String[] all = new String[args.length + 2];
        all[0] = "--server.port=0";
        all[1] = "--spring.application.name=sample-service";
        System.arraycopy(args, 0, all, 2, args.length);
        return new SpringApplicationBuilder(SampleService.class).environment(new MockEnvironment()).run(all);
    }

    private HttpResponse<String> get(ConfigurableApplicationContext app, String path) throws Exception {
        String port = app.getEnvironment().getProperty("local.server.port");
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(30))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /** 서비스와 같은 방식(com.br 스캔)으로 공통 빈을 올린다. */
    @SpringBootApplication(scanBasePackages = "com.br")
    static class SampleService {

        @RestController
        static class SampleController {

            @GetMapping("/sample/contracts/{contractId}")
            String contract(@PathVariable String contractId) {
                return "ok";
            }
        }
    }
}
