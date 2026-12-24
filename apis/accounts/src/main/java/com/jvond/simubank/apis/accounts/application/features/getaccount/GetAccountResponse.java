package com.jvond.simubank.apis.accounts.application.features.getaccount;

import java.util.UUID;
public record GetAccountResponse(UUID id, long balance, long reserved, long available, String currency) {
}
