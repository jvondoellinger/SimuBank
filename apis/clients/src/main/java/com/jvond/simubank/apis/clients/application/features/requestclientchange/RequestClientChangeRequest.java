package com.jvond.simubank.apis.clients.application.features.requestclientchange;

import com.jvond.simubank.apis.clients.domain.valueobjects.Address;
import java.time.LocalDate;
public record RequestClientChangeRequest(String fullName, LocalDate birthDate, Address address) {
    @Override
    public String toString() {
        return "RequestClientChangeRequest[redacted]";
    }
}
