package com.example.invoice.config;

import com.example.invoice.client.FxClient;
import com.example.invoice.logging.OutboundCallLoggingInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.service.registry.ImportHttpServices;

/** Base URL and timeouts: spring.http.serviceclient.fx.* */
@Configuration(proxyBeanMethods = false)
@ImportHttpServices(group = "fx", types = FxClient.class)
public class FxClientConfig {

    @Bean
    RestClientHttpServiceGroupConfigurer fxCallLogging() {
        return groups -> groups.filterByName("fx").forEachClient((group, builder) ->
                builder.requestInterceptor(new OutboundCallLoggingInterceptor("fx-service")));
    }
}
