package com.jvond.simubank.apis.accounts.application.features.getaccount;

import reactor.core.publisher.Mono;
import com.jvond.simubank.apis.accounts.domain.aggregates.BankAccount;
import com.jvond.simubank.apis.accounts.application.AccountService;
import com.jvond.simubank.shared.queries.Query;
import com.jvond.simubank.shared.queries.QueryHandler;
import org.springframework.stereotype.Component;

@Component
public final class GetAccountHandler implements QueryHandler<BankAccount> {
    private final AccountService service;

    public GetAccountHandler(AccountService service) {
        this.service = service;
    }

    @Override
    public Mono<BankAccount> handle(Query<BankAccount> input) {
        GetAccountQuery operation = (GetAccountQuery) input;
        return service.get(operation.userId());
    }
}
