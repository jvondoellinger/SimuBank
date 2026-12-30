package com.jvond.simubank.apis.users.adapters.persistence.r2dbc;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import java.util.UUID;

public interface R2dbcDeletionCancellationRepository
    extends
        R2dbcRepository<DeletionCancellationR2dbcEntity, UUID> {
}
