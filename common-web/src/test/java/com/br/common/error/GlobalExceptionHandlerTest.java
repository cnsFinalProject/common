package com.br.common.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    enum Scope { ACTIVE, ENDED }

    record SearchRequest(Scope scope, LocalDate from) {
    }

    @RestController
    static class SearchController {
        @GetMapping("/search")
        String search(@Validated SearchRequest request) {
            return "ok";
        }
    }

    /** 테스트 classpath에 Bean Validation 구현체가 없어서 @NotNull 대신 쓴다. */
    static class ScopeRequiredValidator implements Validator {
        @Override
        public boolean supports(Class<?> type) {
            return type == SearchRequest.class;
        }

        @Override
        public void validate(Object target, Errors errors) {
            if (((SearchRequest) target).scope() == null) {
                errors.rejectValue("scope", "NotNull", "조회 범위를 골라 주세요.");
            }
        }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new SearchController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .setValidator(new ScopeRequiredValidator())
            .build();

    @Test
    void 쿼리_파라미터_타입이_틀리면_reason에_내부_클래스_이름을_싣지_않는다() throws Exception {
        assertThat(badRequest("/search?scope=ALL"))
                .contains("{\"field\":\"scope\",\"reason\":\"올바른 값을 입력해 주세요.\"}")
                .doesNotContain("java.", "com.br", "Failed to convert");
        assertThat(badRequest("/search?scope=ACTIVE&from=abc"))
                .contains("{\"field\":\"from\",\"reason\":\"올바른 값을 입력해 주세요.\"}")
                .doesNotContain("java.", "com.br", "Failed to convert");
    }

    @Test
    void 제약_위반_문구는_그대로_내보낸다() throws Exception {
        assertThat(badRequest("/search"))
                .contains("{\"field\":\"scope\",\"reason\":\"조회 범위를 골라 주세요.\"}");
    }

    private String badRequest(String uri) throws Exception {
        String body = mvc.perform(get(uri))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(body).contains("\"code\":\"VALIDATION_FAILED\"");
        return body;
    }
}
