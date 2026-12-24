package com.jvond.simubank.apis.payments.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import java.net.URI;

@Service
public final class DeveloperSupportService {
    private final URI link;

    DeveloperSupportService(@Value("${banking.support.enabled:false}") boolean enabled,
                            @Value("${banking.support.payment-link:}") String configured) {
        this.link = enabled ? URI.create(configured) : null;
        if (link != null && (!"https".equals(link.getScheme()) || !"buy.stripe.com".equals(link.getHost())
                || link.getUserInfo() != null || link.getPath().startsWith("/test_"))) {
            throw new IllegalArgumentException("INVALID_DEVELOPER_PAYMENT_LINK");
        }
    }
    public Mono<URI> link() { return Mono.justOrEmpty(link); }
}
