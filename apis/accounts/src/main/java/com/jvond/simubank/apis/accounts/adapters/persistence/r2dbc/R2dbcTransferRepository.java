package com.jvond.simubank.apis.accounts.adapters.persistence.r2dbc;

import java.util.UUID;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Mono;

interface R2dbcTransferRepository extends R2dbcRepository<TransferRow, UUID> {

    Mono<Void> deleteBySourceAccountIsNullAndDestinationAccountIsNull();
}
