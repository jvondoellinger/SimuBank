package com.jvond.simubank.shared.identity;

import java.util.UUID;
import reactor.core.publisher.Mono;

public interface CpfOwnerLookup {
	Mono<UUID> ownerOfCpf(String cpf);
}
