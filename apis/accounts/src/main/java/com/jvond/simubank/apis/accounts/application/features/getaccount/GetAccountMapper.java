package com.jvond.simubank.apis.accounts.application.features.getaccount;

import java.util.UUID;
import com.jvond.simubank.apis.accounts.domain.aggregates.BankAccount;
final class GetAccountMapper {
    private GetAccountMapper() {}
    static GetAccountQuery toQuery(UUID userId) {
        return new GetAccountQuery(userId);
    }
    static GetAccountResponse toResponse(BankAccount result) {
        return new GetAccountResponse(result.id(), result.balance(), result.reserved(), result.available(), "BRL");
    }
}
