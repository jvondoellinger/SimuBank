package com.jvond.simubank.shared.accounts;

import java.util.UUID;
import reactor.core.publisher.Mono;

public interface RecipientDirectory {
	Mono<UUID> resolve(UUID sender, RecipientKey<?> key);
}
