package com.jvond.simubank.apis.accounts.application.features.getaccount;

import java.util.UUID;
import com.jvond.simubank.apis.accounts.domain.aggregates.BankAccount;
import com.jvond.simubank.shared.queries.Query;

public record GetAccountQuery(
	UUID userId
) implements Query<BankAccount> {
}
