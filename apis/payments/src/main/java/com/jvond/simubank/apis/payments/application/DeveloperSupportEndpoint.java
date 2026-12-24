package com.jvond.simubank.apis.payments.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.net.URI;

@RestController
final class DeveloperSupportEndpoint {
    private final URI link;
    DeveloperSupportEndpoint(@Value("${banking.support.enabled:false}") boolean enabled,@Value("${banking.support.payment-link:}") String configured){
        this.link=enabled?URI.create(configured):null;
        if(link!=null&&(!"https".equals(link.getScheme())||!"buy.stripe.com".equals(link.getHost())||link.getUserInfo()!=null||link.getPath().startsWith("/test_")))
            throw new IllegalArgumentException("INVALID_DEVELOPER_PAYMENT_LINK");
    }
    @GetMapping("/api/support/developer") ResponseEntity<SupportLink> get(){
        return link==null?ResponseEntity.notFound().build():ResponseEntity.ok(new SupportLink(link));
    }
    record SupportLink(URI paymentLink){}
}
