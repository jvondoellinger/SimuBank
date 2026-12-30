package com.jvond.simubank.apis.clients.application.features.createclient;

import java.util.UUID;
import com.jvond.simubank.apis.clients.domain.aggregates.Client;
import com.jvond.simubank.apis.clients.domain.valueobjects.Address;
import java.time.LocalDate;
import com.jvond.simubank.shared.commands.Command;

public record CreateClientCommand(UUID userId, String cpf, String fullName, LocalDate birthDate, Address address)
    implements
        Command<Client> {
    @Override
    public String toString() {
        return "CreateClientCommand[redacted]";
    }
}
