package com.br.common.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.br.common.error.BusinessException;
import com.br.common.error.CommonErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

class CurrentUserArgumentResolverTest {

    private final CurrentUserArgumentResolver resolver = new CurrentUserArgumentResolver();

    @Test
    void 헤더로_AuthUser를_만든다() {
        AuthUser user = resolve("42", "ADMIN");
        assertThat(user.userId()).isEqualTo(42L);
        assertThat(user.isAdmin()).isTrue();
    }

    @Test
    void 아이디가_없거나_숫자가_아니거나_역할이_틀리면_401() {
        for (String[] h : new String[][] {{null, "USER"}, {"abc", "USER"}, {"1", "ROOT"}}) {
            assertThatThrownBy(() -> resolve(h[0], h[1]))
                    .isInstanceOf(BusinessException.class)
                    .extracting(e -> ((BusinessException) e).getErrorCode())
                    .isEqualTo(CommonErrorCode.UNAUTHENTICATED);
        }
    }

    private AuthUser resolve(String userId, String role) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (userId != null) {
            request.addHeader("X-User-Id", userId);
        }
        request.addHeader("X-User-Role", role);
        return resolver.resolveArgument(null, null, new ServletWebRequest(request), null);
    }
}
