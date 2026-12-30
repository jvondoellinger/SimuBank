package com.jvond.simubank.apis.clients.application.features.getclient;

import java.util.UUID;
import com.jvond.simubank.apis.clients.domain.aggregates.Client;
import com.jvond.simubank.shared.queries.Query;

public record GetClientQuery(UUID userId) implements Query<Client> {
    @Override
    public String toString() {
        return "GetClientQuery[redacted]";
    }
}
