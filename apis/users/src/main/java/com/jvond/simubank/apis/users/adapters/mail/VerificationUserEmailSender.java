package com.jvond.simubank.apis.users.adapters.mail;

import com.jvond.simubank.apis.users.domain.ports.UserEmailSender;
import com.jvond.simubank.apis.users.domain.valueobjects.Email;
import com.jvond.simubank.shared.email.EmailMessage;
import com.jvond.simubank.shared.email.EmailSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;
import java.net.URI;
import java.util.Set;
import java.util.UUID;

@Component
public final class VerificationUserEmailSender implements UserEmailSender {
    private final EmailSender sender;
    private final URI publicBaseUrl;

    public VerificationUserEmailSender(EmailSender sender, @Value("${users.verification.public-base-url}") URI publicBaseUrl) {
        boolean loopback = publicBaseUrl != null && Set.of("localhost", "127.0.0.1", "[::1]").contains(publicBaseUrl.getHost() == null ? "" : publicBaseUrl.getHost());
        if (publicBaseUrl == null || publicBaseUrl.getHost() == null || publicBaseUrl.getUserInfo() != null
                || publicBaseUrl.getQuery() != null || publicBaseUrl.getFragment() != null
                || !("https".equalsIgnoreCase(publicBaseUrl.getScheme()) || (loopback && "http".equalsIgnoreCase(publicBaseUrl.getScheme())))) {
            throw new IllegalArgumentException("USERS_PUBLIC_BASE_URL requires HTTPS without credentials, query, or fragment; HTTP is allowed only on loopback.");
        }
        this.sender = sender;
        this.publicBaseUrl = publicBaseUrl;
    }

    @Override
    public Mono<Void> sendVerification(UUID userId, Email email, String code) {
        return Mono.defer(() -> {
            URI link = UriComponentsBuilder.fromUri(publicBaseUrl).path("/users/verify")
                    .queryParam("userId", userId).queryParam("code", code).build().toUri();
            return sender.send(new EmailMessage(email.value(), "Verify your SimuBank email",
                    "Your SimuBank verification code is: " + code
                            + "\nThis code expires in 15 minutes and can only be used once.",
                    publicBaseUrl, "Verify email", link));
        });
    }
}
