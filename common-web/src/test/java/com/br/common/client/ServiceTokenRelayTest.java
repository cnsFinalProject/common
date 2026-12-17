package com.br.common.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.br.common.web.ServiceTokenInterceptor;
import feign.RequestTemplate;
import org.junit.jupiter.api.Test;

class ServiceTokenRelayTest {

    private final FeignCommonConfig config = new FeignCommonConfig();

    @Test
    void 다른_서비스를_부를_때_서비스_토큰을_싣는다() {
        RequestTemplate template = new RequestTemplate();
        config.serviceToken("secret").apply(template);
        assertThat(template.headers().get(ServiceTokenInterceptor.HEADER)).containsExactly("secret");
    }

    @Test
    void 토큰을_설정하지_않았으면_헤더를_싣지_않는다() {
        RequestTemplate template = new RequestTemplate();
        config.serviceToken("").apply(template);
        assertThat(template.headers()).doesNotContainKey(ServiceTokenInterceptor.HEADER);
    }
}
