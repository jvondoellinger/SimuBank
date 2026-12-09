package com.jvond.simubank.apis.users.configs;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;

@Configuration(proxyBeanMethods = false)
public class UsersPersistenceConfiguration {
    @Bean
    TransactionalOperator usersTransactions(ReactiveTransactionManager manager) {
        return TransactionalOperator.create(manager);
    }
}
