package com.jvond.simubank.apis.users.adapters.persistence.r2dbc;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import java.util.UUID;

public interface R2dbcEmailVerificationRepository extends R2dbcRepository<EmailVerificationR2dbcEntity, UUID> { }
