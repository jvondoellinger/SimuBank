package com.jvond.simubank.apis.users.adapters.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface JpaEmailVerificationRepository extends JpaRepository<EmailVerificationJpaEntity, UUID> { }
