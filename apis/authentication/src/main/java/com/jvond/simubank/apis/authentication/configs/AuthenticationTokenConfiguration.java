package com.jvond.simubank.apis.authentication.configs;

import com.jvond.simubank.apis.authentication.adapters.tokens.NimbusAuthenticationTokenCodec;
import com.jvond.simubank.apis.authentication.domain.ports.AuthenticationTokenCodec;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.time.Clock;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuthenticationProperties.class)
public class AuthenticationTokenConfiguration {
    @Bean
    AuthenticationTokenCodec authenticationTokenCodec(AuthenticationProperties properties) {
        return new NimbusAuthenticationTokenCodec(properties, Clock.systemUTC());
    }
}
