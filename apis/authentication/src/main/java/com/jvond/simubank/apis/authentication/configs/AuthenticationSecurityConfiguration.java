package com.jvond.simubank.apis.authentication.configs;

import com.jvond.simubank.apis.authentication.adapters.security.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.AuthenticationWebFilter;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.security.web.server.util.matcher.*;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import static com.jvond.simubank.apis.authentication.domain.exceptions.AuthenticationException.Reason.*;

@Configuration(proxyBeanMethods = false)
@EnableWebFluxSecurity
public class AuthenticationSecurityConfiguration {
    @Bean
    SecurityWebFilterChain authenticationSecurity(ServerHttpSecurity http, CookieAuthenticationManager manager,
                                                CookieAuthenticationConverter converter, SecurityErrorWriter errors,
                                                SecurityRequestGuard guard, CorsConfigurationSource cors) {
        ServerWebExchangeMatcher publicRoutes = ServerWebExchangeMatchers.matchers(
                ServerWebExchangeMatchers.pathMatchers(HttpMethod.OPTIONS, "/**"),
                ServerWebExchangeMatchers.pathMatchers(HttpMethod.GET, "/users/verify", "/actuator/health", "/actuator/health/liveness"),
                ServerWebExchangeMatchers.pathMatchers(HttpMethod.POST,
                        "/api/authentication/login", "/api/users/register", "/internal/payments/stripe/webhook"),
                ServerWebExchangeMatchers.pathMatchers(HttpMethod.POST, SecurityRequestGuard.QSTASH_ROUTES.toArray(String[]::new)),
                ServerWebExchangeMatchers.pathMatchers(HttpMethod.POST, SecurityRequestGuard.CODE_ROUTES.toArray(String[]::new)));
        AuthenticationWebFilter cookies = new AuthenticationWebFilter(manager);
        cookies.setServerAuthenticationConverter(converter);
        cookies.setRequiresAuthenticationMatcher(new NegatedServerWebExchangeMatcher(publicRoutes));
        cookies.setSecurityContextRepository(NoOpServerSecurityContextRepository.getInstance());
        cookies.setAuthenticationFailureHandler((exchange, failure) -> errors.write(exchange.getExchange(),
                failure instanceof SecurityAuthenticationFailure security ? security.reason() : INVALID_TOKEN));

        return http
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .requestCache(ServerHttpSecurity.RequestCacheSpec::disable)
                .cors(spec -> spec.configurationSource(cors))
                // Exact Origin validation is applied to unsafe cookie-authenticated operations by the guard.
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .exceptionHandling(spec -> spec
                        .authenticationEntryPoint((exchange, error) -> errors.write(exchange, INVALID_TOKEN))
                        .accessDeniedHandler((exchange, error) -> errors.write(exchange, ACCESS_DENIED)))
                .authorizeExchange(spec -> spec
                        .matchers(publicRoutes).permitAll()
                        .pathMatchers("/actuator/**").hasRole("ADMIN")
                        .pathMatchers(HttpMethod.GET, "/api/users", "/api/users/by-email", "/api/authentication/users/*/sessions").hasRole("ADMIN")
                        .pathMatchers(HttpMethod.POST, "/api/users", "/api/users/block", "/api/users/unblock").hasRole("ADMIN")
                        .pathMatchers(HttpMethod.DELETE, "/api/authentication/users/*/sessions/*").hasRole("ADMIN")
                        .anyExchange().authenticated())
                .addFilterBefore(guard::filter, SecurityWebFiltersOrder.AUTHENTICATION)
                .addFilterAt(cookies, SecurityWebFiltersOrder.AUTHENTICATION)
                .build();
    }
}
