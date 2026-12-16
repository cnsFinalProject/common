package com.br.common.auth;

import com.br.common.error.BusinessException;
import com.br.common.error.CommonErrorCode;
import com.br.common.web.GatewayHeaders;
import java.util.function.Function;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentUser.class)
                && AuthUser.class.equals(parameter.getParameterType());
    }

    @Override
    public AuthUser resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                    NativeWebRequest request, WebDataBinderFactory binderFactory) {
        return new AuthUser(
                parse(request.getHeader(GatewayHeaders.USER_ID), Long::parseLong),
                parse(request.getHeader(GatewayHeaders.USER_ROLE), UserRole::valueOf),
                request.getHeader(GatewayHeaders.SESSION_ID),
                request.getHeader(GatewayHeaders.DEVICE_ID));
    }

    /** 빠졌거나 형식이 틀리면 401. NumberFormatException도 IllegalArgumentException이다. */
    private static <T> T parse(String value, Function<String, T> parser) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
        }
        try {
            return parser.apply(value.trim());
        } catch (IllegalArgumentException e) {
            throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
        }
    }
}
