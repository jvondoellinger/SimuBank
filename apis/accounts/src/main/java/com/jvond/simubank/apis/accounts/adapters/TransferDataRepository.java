package com.jvond.simubank.apis.accounts.adapters;

import java.util.UUID;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Mono;

interface TransferDataRepository extends R2dbcRepository<TransferRow, UUID> {

    Mono<Void> deleteBySourceAccountIsNullAndDestinationAccountIsNull();
}
