package com.jvond.simubank.apis.clients.application.features.requestclientchange;

import java.util.UUID;
public record RequestClientChangeResponse(UUID requestId) {
    @Override
    public String toString() {
        return "RequestClientChangeResponse[redacted]";
    }
}
