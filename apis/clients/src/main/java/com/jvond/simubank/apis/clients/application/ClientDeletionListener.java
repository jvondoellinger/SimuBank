package com.jvond.simubank.apis.clients.application;

import com.jvond.simubank.apis.clients.domain.ports.ClientRepository;
import com.jvond.simubank.shared.events.UserDeleted;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;
import java.time.Duration;

@Component
final class ClientDeletionListener {
    private final ClientRepository clients;
    private final TransactionalOperator transactions;

    ClientDeletionListener(ClientRepository clients, ReactiveTransactionManager manager) {
        this.clients = clients;
        this.transactions = TransactionalOperator.create(manager);
    }

    @EventListener
    public void onUserDeleted(UserDeleted event) {
        transactions.transactional(clients.deleteByUser(event.userId())).block(Duration.ofSeconds(30));
    }
}
