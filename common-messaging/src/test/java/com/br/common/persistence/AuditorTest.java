package com.br.common.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class AuditorTest {

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
        Auditor.setServiceName(null);
    }

    private void request(String userId, String role) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        if (userId != null) req.addHeader("X-User-Id", userId);
        if (role != null) req.addHeader("X-User-Role", role);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
    }

    @Test
    void 회원_요청이면_MBR() {
        request("123", "USER");
        assertThat(Auditor.current()).isEqualTo("MBR:123");
    }

    @Test
    void 관리자_요청이면_OPTR() {
        request("5", "ADMIN");
        assertThat(Auditor.current()).isEqualTo("OPTR:5");
    }

    @Test
    void 요청이_없으면_서비스_이름() {
        Auditor.setServiceName("trade-service");
        assertThat(Auditor.current()).isEqualTo("SVC:trade-service");
    }

    @Test
    void 가입_요청처럼_회원번호가_없거나_이상하면_서비스_이름() {
        Auditor.setServiceName("user-service");
        request(null, null);
        assertThat(Auditor.current()).isEqualTo("SVC:user-service");
        request("0", "USER");
        assertThat(Auditor.current()).isEqualTo("SVC:user-service");
    }

    @Test
    void 이름_없는_설정이_뜨면_앞선_이름을_지운다() {
        new AuditorConfig("trade-service");
        new AuditorConfig("");
        assertThat(Auditor.current()).isEqualTo("SVC:unknown-service");
    }

    @Test
    void DB_CHECK_모양과_맞는다() {
        String re = "^(MBR:[1-9][0-9]*|OPTR:[1-9][0-9]*|SVC:[a-z]+(-[a-z]+)*-service)$";
        request("42", "USER");
        assertThat(Auditor.current()).matches(re);
        RequestContextHolder.resetRequestAttributes();
        assertThat(Auditor.current()).matches(re);
    }
}
