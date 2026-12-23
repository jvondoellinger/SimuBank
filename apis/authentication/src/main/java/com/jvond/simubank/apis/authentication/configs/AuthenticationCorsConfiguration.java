package com.jvond.simubank.apis.authentication.configs;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import java.util.List;

@Configuration(proxyBeanMethods = false)
public class AuthenticationCorsConfiguration {
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    CorsWebFilter authenticationCorsFilter(AuthenticationCookieProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.allowedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Content-Type"));
        cors.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/authentication/**", cors);
        source.registerCorsConfiguration("/api/users/**", cors);
        source.registerCorsConfiguration("/api/users", cors);
        return new CorsWebFilter(source);
    }
}
