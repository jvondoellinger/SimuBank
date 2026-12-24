package com.jvond.simubank.shared.accounts;

import com.jvond.simubank.shared.money.Money;
import reactor.core.publisher.Mono;
import java.util.UUID;

public interface AccountLedger {
    Mono<Void> apply(UUID userId, UUID reference, Operation operation, Money amount);
    enum Operation { RESERVE, CAPTURE, RELEASE, DEPOSIT, REFUND, REVERSE_DEPOSIT, TRANSFER_DEBIT, TRANSFER_CREDIT }
}
