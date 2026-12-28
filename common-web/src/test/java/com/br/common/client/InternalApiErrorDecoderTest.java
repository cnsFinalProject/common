package com.br.common.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.br.common.error.BusinessException;
import com.br.common.error.CommonErrorCode;
import com.sun.net.httpserver.HttpServer;
import feign.Feign;
import feign.Request;
import feign.RequestLine;
import feign.Response;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

class InternalApiErrorDecoderTest {

    interface UserApi {
        @RequestLine("POST /internal/approvals/consume")
        String consume(String body);
    }

    private final InternalApiErrorDecoder decoder = new InternalApiErrorDecoder(JsonMapper.builder().build());

    // 앱은 401 UNAUTHENTICATED를 받으면 사용자를 로그인 화면으로 보낸다
    @Test
    void 서비스_토큰이_틀려_받은_401은_503으로_바꾼다() {
        assertUpstreamUnavailable(decode(401, "UNAUTHENTICATED"));
    }

    // 본문을 실어 보낸 요청이 401을 받으면 JDK가 응답 본문을 버려 코드를 읽을 수 없다
    @Test
    void 본문_있는_POST가_받은_401도_503으로_바꾼다() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            byte[] body = "{\"code\":\"UNAUTHENTICATED\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(401, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            UserApi api = Feign.builder().errorDecoder(decoder)
                    .target(UserApi.class, "http://127.0.0.1:" + server.getAddress().getPort());

            assertUpstreamUnavailable(catchThrowable(() -> api.consume("{}")));
        } finally {
            server.stop(0);
        }
    }

    @ParameterizedTest
    @CsvSource({"401, TOKEN_EXPIRED", "403, NOT_PARTY", "404, NOT_FOUND", "409, INVALID_STATE"})
    void 다른_4xx는_상대가_준_코드와_상태를_그대로_싣는다(int status, String code) {
        assertThat(decode(status, code)).isInstanceOfSatisfying(InternalApiException.class, e -> {
            assertThat(e.is(code)).isTrue();
            assertThat(e.getErrorCode().status().value()).isEqualTo(status);
        });
    }

    private static void assertUpstreamUnavailable(Throwable e) {
        assertThat(e).isNotInstanceOf(InternalApiException.class)
                .isInstanceOfSatisfying(BusinessException.class,
                        b -> assertThat(b.getErrorCode()).isEqualTo(CommonErrorCode.UPSTREAM_UNAVAILABLE));
    }

    private Exception decode(int status, String code) {
        return decoder.decode("UserClient#getSummary(Long)", Response.builder()
                .status(status)
                .request(Request.create(Request.HttpMethod.GET, "http://user/internal/users/1/summary", Map.of(),
                        null, StandardCharsets.UTF_8, null))
                .body("{\"code\":\"%s\",\"message\":\"문장\",\"traceId\":\"t\"}".formatted(code), StandardCharsets.UTF_8)
                .build());
    }
}
