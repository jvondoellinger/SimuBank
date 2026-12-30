package com.jvond.simubank.apis.accounts.application.features.getaccount;

import com.jvond.simubank.apis.accounts.domain.aggregates.BankAccount;
import com.jvond.simubank.shared.money.Money;
import java.util.UUID;

final class GetAccountMapper {
    private GetAccountMapper() {}
    static GetAccountQuery toQuery(UUID userId) {
        return new GetAccountQuery(userId);
    }
    static GetAccountResponse toResponse(BankAccount result) {
        return new GetAccountResponse(
                result.id(),
                result.balance(),
                result.reserved(),
                result.available(),
                Money.BRL);
    }
}
