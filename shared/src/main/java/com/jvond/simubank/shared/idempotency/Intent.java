package com.jvond.simubank.shared.idempotency;

import java.util.UUID;

/**
 * <p><strong>en-US:</strong> Base intent with an idempotency key generated once per instance.</p>
 *
 * <p><strong>pt-BR:</strong> Intenção base com uma chave de idempotência gerada uma vez por instância.</p>
 */
public class Intent {
    private final UUID idempotencyKey = UUID.randomUUID();

    protected Intent() {
    }

    public static Intent createIntent() {
        return new Intent();
    }

    /**
     * <p><strong>en-US:</strong> Returns the same UUID for the lifetime of this intent.</p>
     *
     * <p><strong>pt-BR:</strong> Retorna o mesmo UUID durante toda a vida desta intenção.</p>
     *
     * @return en-US: this intent's idempotency key; pt-BR: chave de idempotência desta intenção
     */
    public UUID getIdempotencyKey() {
        return idempotencyKey;
    }
}
