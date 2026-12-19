package com.br.common.test;

import com.br.common.auth.UserRole;
import com.br.common.web.GatewayHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Gateway 검증이 끝난 서비스 요청을 MockMvc에서 재현한다. Gateway 보안 검증용은 아니다. */
public final class GatewayTestHeaders {

    private GatewayTestHeaders() {
    }

    /** 이미 USER가 생성된 요청. PENDING 회원의 가입 단계 제한은 서비스에서 검증한다. */
    public static RequestPostProcessor member(long userId, String sessionId, String traceId) {
        return account(userId, UserRole.USER, sessionId, traceId);
    }

    /** USER 생성 전 가입 요청 토큰을 사용한 요청. 회원·역할·세션 헤더를 제거한다. */
    public static RequestPostProcessor signup(String signupId, String traceId) {
        return request -> {
            request.removeHeader(GatewayHeaders.USER_ID);
            request.removeHeader(GatewayHeaders.USER_ROLE);
            request.removeHeader(GatewayHeaders.SESSION_ID);
            replaceHeader(request, GatewayHeaders.SIGNUP_ID, signupId);
            replaceHeader(request, GatewayHeaders.TRACE_ID, traceId);
            return request;
        };
    }

    /** 운영자 번호를 회원용 Gateway 헤더에 담는 현재 공통 인증 계약을 따른다. */
    public static RequestPostProcessor admin(long operatorId, String sessionId, String traceId) {
        return account(operatorId, UserRole.ADMIN, sessionId, traceId);
    }

    private static RequestPostProcessor account(long id, UserRole role, String sessionId, String traceId) {
        return request -> {
            request.removeHeader(GatewayHeaders.SIGNUP_ID);
            replaceHeader(request, GatewayHeaders.USER_ID, Long.toString(id));
            replaceHeader(request, GatewayHeaders.USER_ROLE, role.name());
            replaceHeader(request, GatewayHeaders.SESSION_ID, sessionId);
            replaceHeader(request, GatewayHeaders.TRACE_ID, traceId);
            return request;
        };
    }

    private static void replaceHeader(MockHttpServletRequest request, String name, String value) {
        request.removeHeader(name);
        request.addHeader(name, value);
    }
}
