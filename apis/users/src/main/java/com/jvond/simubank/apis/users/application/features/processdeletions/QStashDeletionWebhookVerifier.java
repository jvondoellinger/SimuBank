package com.jvond.simubank.apis.users.application.features.processdeletions;

import com.jvond.simubank.shared.jobs.QStashSignatureVerifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public final class QStashDeletionWebhookVerifier {
    private final QStashSignatureVerifier verifier;

    public QStashDeletionWebhookVerifier(
        @Value("${users.deletion.webhook.current-signing-key:}") String currentKey,
        @Value("${users.deletion.webhook.next-signing-key:}") String nextKey,
        @Value("${users.deletion.webhook.url:}") String destination,
        ObjectMapper json) {
        verifier = new QStashSignatureVerifier(currentKey, nextKey, destination, json);
    }

    public boolean verify(String signature, byte[] body) {
        return verifier.verify(signature, body);
    }
}
