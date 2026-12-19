package com.br.common.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.br.common.web.GatewayHeaders;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@DisplayName("Gateway 검증 후 내부 요청 헤더")
class GatewayTestHeadersTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new HeaderController()).build();

    @Nested
    @DisplayName("회원과 운영자")
    class Account {

        @Test
        void 회원_번호와_세션과_추적번호를_전달한다() throws Exception {
            MockHttpServletRequest request = mvc.perform(get("/headers")
                    .with(GatewayTestHeaders.member(42L, "session-a", "trace-a")))
                    .andReturn().getRequest();
            assertThat(request.getHeader(GatewayHeaders.USER_ID)).isEqualTo("42");
            assertThat(request.getHeader(GatewayHeaders.USER_ROLE)).isEqualTo("USER");
            assertThat(request.getHeader(GatewayHeaders.SESSION_ID)).isEqualTo("session-a");
            assertThat(request.getHeader(GatewayHeaders.TRACE_ID)).isEqualTo("trace-a");
            assertThat(request.getHeader(GatewayHeaders.SIGNUP_ID)).isNull();
        }

        @Test
        void 운영자_역할을_전달하고_가입_헤더를_제거한다() throws Exception {
            MvcResult result = mvc.perform(get("/headers")
                    .with(GatewayTestHeaders.signup("signup-a", "trace-old"))
                    .with(GatewayTestHeaders.admin(7L, "session-admin", "trace-admin")))
                    .andReturn();
            MockHttpServletRequest request = result.getRequest();
            assertThat(result.getResponse().getContentAsString()).isEqualTo("trace-admin");
            assertThat(request.getHeader(GatewayHeaders.USER_ID)).isEqualTo("7");
            assertThat(request.getHeader(GatewayHeaders.USER_ROLE)).isEqualTo("ADMIN");
            assertThat(request.getHeader(GatewayHeaders.SESSION_ID)).isEqualTo("session-admin");
            assertThat(request.getHeader(GatewayHeaders.SIGNUP_ID)).isNull();
            assertThat(request.getHeader(GatewayHeaders.TRACE_ID)).isEqualTo("trace-admin");
        }
    }

    @Test
    void 가입_요청은_회원_헤더를_남기지_않는다() throws Exception {
        MockHttpServletRequest request = mvc.perform(get("/headers")
                .with(GatewayTestHeaders.member(42L, "session-a", "trace-old"))
                .with(GatewayTestHeaders.signup("signup-a", "trace-new")))
                .andReturn().getRequest();
        assertThat(request.getHeader(GatewayHeaders.SIGNUP_ID)).isEqualTo("signup-a");
        assertThat(request.getHeader(GatewayHeaders.TRACE_ID)).isEqualTo("trace-new");
        assertThat(request.getHeader(GatewayHeaders.USER_ID)).isNull();
        assertThat(request.getHeader(GatewayHeaders.USER_ROLE)).isNull();
        assertThat(request.getHeader(GatewayHeaders.SESSION_ID)).isNull();
    }

    @Test
    void 같은_헤더는_교체하고_기기_헤더는_보존한다() throws Exception {
        MockHttpServletRequest request = mvc.perform(get("/headers")
                .header(GatewayHeaders.DEVICE_ID, "device-a")
                .header(GatewayHeaders.TRACE_ID, "trace-old-1", "trace-old-2")
                .with(GatewayTestHeaders.admin(7L, "session-admin", "trace-admin"))
                .with(GatewayTestHeaders.member(42L, "session-a", "trace-a")))
                .andReturn().getRequest();

        assertThat(Collections.list(request.getHeaders(GatewayHeaders.USER_ID))).containsExactly("42");
        assertThat(Collections.list(request.getHeaders(GatewayHeaders.USER_ROLE))).containsExactly("USER");
        assertThat(Collections.list(request.getHeaders(GatewayHeaders.SESSION_ID))).containsExactly("session-a");
        assertThat(Collections.list(request.getHeaders(GatewayHeaders.TRACE_ID))).containsExactly("trace-a");
        assertThat(request.getHeader(GatewayHeaders.DEVICE_ID)).isEqualTo("device-a");
    }

    @RestController
    static class HeaderController {
        @GetMapping("/headers")
        String headers(HttpServletRequest request) {
            return request.getHeader(GatewayHeaders.TRACE_ID);
        }
    }
}
