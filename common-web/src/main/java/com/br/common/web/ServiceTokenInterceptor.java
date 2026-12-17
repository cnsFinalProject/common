package com.br.common.web;

import com.br.common.error.BusinessException;
import com.br.common.error.CommonErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 서비스끼리 부르는 /internal/** 는 X-Service-Token이 이 서비스의 서비스 토큰(환경 변수 SERVICE_TOKEN)과 같아야 통과한다.
 * 토큰을 설정하지 않은 서비스는 내부 호출을 모두 거절한다. 틀리면 401 UNAUTHENTICATED.
 */
public class ServiceTokenInterceptor implements HandlerInterceptor {

    public static final String HEADER = "X-Service-Token";

    private final byte[] expected;

    public ServiceTokenInterceptor(String serviceToken) {
        this.expected = serviceToken == null ? new byte[0] : serviceToken.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String token = request.getHeader(HEADER);
        // 걸린 시간으로 토큰을 알아내지 못하게 길이와 상관없이 끝까지 비교한다.
        if (expected.length == 0 || token == null
                || !MessageDigest.isEqual(expected, token.getBytes(StandardCharsets.UTF_8))) {
            throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
        }
        return true;
    }
}
