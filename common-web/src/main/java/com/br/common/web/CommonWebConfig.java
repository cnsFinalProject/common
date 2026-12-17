package com.br.common.web;

import com.br.common.auth.CurrentUserArgumentResolver;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CommonWebConfig implements WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(CommonWebConfig.class);

    private final String serviceToken;

    public CommonWebConfig(@Value("${SERVICE_TOKEN:}") String serviceToken) {
        this.serviceToken = serviceToken;
        if (serviceToken.isBlank()) {
            log.warn("SERVICE_TOKEN이 없어 /internal/** 요청을 모두 거절하고, 다른 서비스를 부를 때 토큰을 싣지 않는다");
        }
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CurrentUserArgumentResolver());
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ServiceTokenInterceptor(serviceToken)).addPathPatterns("/internal/**");
    }
}
