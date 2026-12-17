package com.br.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.br.common.error.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class ServiceTokenInterceptorTest {

    @RestController
    static class PingController {
        @GetMapping({"/internal/ping", "/api/v1/ping"})
        String ping() {
            return "ok";
        }
    }

    private static MockMvc mvc(String configuredToken) {
        return MockMvcBuilders.standaloneSetup(new PingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addMappedInterceptors(new String[] {"/internal/**"}, new ServiceTokenInterceptor(configuredToken))
                .build();
    }

    private static MockHttpServletRequestBuilder internal(String token) {
        MockHttpServletRequestBuilder request = get("/internal/ping");
        return token == null ? request : request.header(ServiceTokenInterceptor.HEADER, token);
    }

    @Test
    void 토큰이_같으면_내부_API를_통과한다() throws Exception {
        mvc("secret").perform(internal("secret")).andExpect(status().isOk());
    }

    @Test
    void 토큰이_없거나_다르면_401_UNAUTHENTICATED() throws Exception {
        MockMvc mvc = mvc("secret");
        for (String token : new String[] {null, "", "wrong", "secret "}) {
            // jsonPath()는 hamcrest가 있어야 해서 본문 문자열로 확인한다.
            String body = mvc.perform(internal(token))
                    .andExpect(status().isUnauthorized())
                    .andReturn().getResponse().getContentAsString();
            assertThat(body).contains("\"code\":\"UNAUTHENTICATED\"");
        }
    }

    @Test
    void 서비스_토큰을_설정하지_않았으면_내부_API를_모두_거절한다() throws Exception {
        MockMvc mvc = mvc("");
        mvc.perform(internal("")).andExpect(status().isUnauthorized());
        mvc.perform(internal("anything")).andExpect(status().isUnauthorized());
    }

    @Test
    void 내부_API가_아닌_주소는_토큰을_보지_않는다() throws Exception {
        mvc("secret").perform(get("/api/v1/ping")).andExpect(status().isOk());
    }
}
