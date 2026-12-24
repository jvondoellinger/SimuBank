package com.jvond.simubank.apis.clients.domain.ports;

import com.jvond.simubank.apis.clients.domain.valueobjects.Address;
import reactor.core.publisher.Mono;

public interface AddressValidator {
    Mono<Void> validate(Address address);
}
