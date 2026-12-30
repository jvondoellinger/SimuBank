package com.jvond.simubank.apis.accounts.application.features.getaccount;

import java.util.Currency;
import java.util.UUID;

public record GetAccountResponse(
        UUID id,
        long balance,
        long reserved,
        long available,
        Currency currency) {
}
