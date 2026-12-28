package com.br.common.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.sun.net.httpserver.HttpServer;
import feign.Feign;
import feign.FeignException;
import feign.Param;
import feign.Request;
import feign.RequestLine;
import feign.RetryableException;
import feign.Retryer;
import feign.codec.DecodeException;
import feign.codec.EncodeException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

// 주소에 아이디가 들어가는 내부 호출이 실패해도 그 값이 로그에 남지 않는지 본다. 실제 Feign 예외를 만들어 처리기에 넘긴다
class UpstreamFailureLogTest {

    private static final String LOGIN_ID = "secretid01";

    interface UserApi {
        @RequestLine("GET /internal/users/by-login-id/{loginId}")
        String findByLoginId(@Param("loginId") String loginId);
    }

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private HttpServer server;
    private volatile boolean headersFirst;

    @BeforeEach
    void setUp() throws IOException {
        logs.start();
        logger.addAppender(logs);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            byte[] body = "{\"userId\":\"SECRETNAME\"}".getBytes(StandardCharsets.UTF_8);
            if (headersFirst) {
                exchange.sendResponseHeaders(200, body.length);
            }
            try {
                Thread.sleep(1_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            if (!headersFirst) {
                exchange.sendResponseHeaders(200, body.length);
            }
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(logs);
        server.stop(0);
    }

    @Test
    void 시간_초과면_503이고_로그에는_호출_이름과_원인만_남는다() {
        RetryableException e = catchThrowableOfType(RetryableException.class,
                () -> client(200, server.getAddress().getPort()).findByLoginId(LOGIN_ID));
        // 고치기 전에 로그로 나가던 값이다
        assertThat(e.getMessage()).contains(LOGIN_ID);

        assertThat(handler.handleUpstreamTimeout(e).getStatusCode().value()).isEqualTo(503);

        assertThat(logged()).doesNotContain(LOGIN_ID).doesNotContain("by-login-id")
                .contains("UPSTREAM_UNAVAILABLE", "UserApi#findByLoginId(String)", "SocketTimeoutException");
        assertThat(logs.list).allMatch(event -> event.getThrowableProxy() == null);
    }

    @Test
    void 연결이_안_돼도_로그에_주소가_남지_않는다() {
        int closedPort = server.getAddress().getPort();
        server.stop(0);

        RetryableException e = catchThrowableOfType(RetryableException.class,
                () -> client(2_000, closedPort).findByLoginId(LOGIN_ID));
        assertThat(e.getMessage()).contains(LOGIN_ID);

        handler.handleUpstreamTimeout(e);

        assertThat(logged()).doesNotContain(LOGIN_ID).contains("UserApi#findByLoginId(String)", "ConnectException");
        assertThat(logs.list).allMatch(event -> event.getThrowableProxy() == null);
    }

    @Test
    void 응답_본문을_읽지_못하면_500이고_본문의_값이_로그에_남지_않는다() {
        UserApi api = Feign.builder().retryer(Retryer.NEVER_RETRY)
                .options(new Request.Options(1, TimeUnit.SECONDS, 3, TimeUnit.SECONDS, false))
                .decoder((response, type) -> {
                    throw new IllegalStateException("Cannot deserialize value from String \"SECRETNAME\"");
                })
                .target(UserApi.class, "http://127.0.0.1:" + server.getAddress().getPort());

        DecodeException e = catchThrowableOfType(DecodeException.class, () -> api.findByLoginId(LOGIN_ID));
        assertThat(e.getMessage()).contains("SECRETNAME");

        assertThat(handler.handleUpstreamBody(e).getStatusCode().value()).isEqualTo(500);

        assertThat(logged()).doesNotContain("SECRETNAME").doesNotContain(LOGIN_ID)
                .contains("INTERNAL_ERROR", "UserApi#findByLoginId(String)");
        // 스택도 남기지 않는다. 스택의 원인 메시지에 본문 값이 들어 있다
        assertThat(logs.list).allMatch(event -> event.getThrowableProxy() == null);
    }

    @Test
    void 헤더만_오고_본문이_멈춰도_로그에_주소가_남지_않는다() {
        headersFirst = true;

        FeignException e = catchThrowableOfType(FeignException.class,
                () -> client(200, server.getAddress().getPort()).findByLoginId(LOGIN_ID));
        // 시간 초과인데 RetryableException도 DecodeException도 아니다
        assertThat(e).isExactlyInstanceOf(FeignException.class);
        assertThat(e.getMessage()).contains(LOGIN_ID);

        assertThat(handler.handleUpstreamBody(e).getStatusCode().value()).isEqualTo(500);

        assertThat(logged()).doesNotContain(LOGIN_ID)
                .contains("INTERNAL_ERROR", "UserApi#findByLoginId(String)", "SocketTimeoutException");
        assertThat(logs.list).allMatch(event -> event.getThrowableProxy() == null);
    }

    @Test
    void 요청을_만들다_실패하면_우리_버그라_스택을_남긴다() {
        assertThat(handler.handleUpstreamBody(new EncodeException("요청 본문을 만들지 못함")).getStatusCode().value())
                .isEqualTo(500);

        assertThat(logged()).doesNotContain("응답을 읽지 못함");
        assertThat(logs.list).singleElement().satisfies(event -> assertThat(event.getThrowableProxy()).isNotNull());
    }

    private static UserApi client(int readTimeoutMillis, int port) {
        return Feign.builder().retryer(Retryer.NEVER_RETRY)
                .options(new Request.Options(1_000, TimeUnit.MILLISECONDS, readTimeoutMillis, TimeUnit.MILLISECONDS,
                        false))
                .target(UserApi.class, "http://127.0.0.1:" + port);
    }

    private String logged() {
        return logs.list.stream().map(ILoggingEvent::getFormattedMessage).collect(Collectors.joining("\n"));
    }
}
