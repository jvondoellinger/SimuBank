package com.jvond.simubank.apis.users.adapters.persistence;

/**
 * <p><strong>en-US:</strong> User persistence operations and their read or write classification.</p>
 *
 * <p><strong>pt-BR:</strong> Operações de persistência de usuários e sua classificação de leitura ou escrita.</p>
 */
enum PersistenceOperation {
    SAVE(true),
    FIND_BY_ID(false),
    FIND_ALL(false),
    EXISTS_BY_ID(false),
    FIND_BY_EMAIL(false),
    EXISTS_BY_EMAIL(false),
    FIND_BY_STATUS(false),
    FIND_PAGE(false),
    FIND_DUE_BATCH(false),
    FIND_DUE_FOR_DELETION(false),
    PURGE(true),
    DELETE_BY_ID(true),
    VERIFICATION_READ(false),
    VERIFICATION_SAVE(true),
    VERIFICATION_COMPLETE(true),
    RECOVERY_ACCOUNT_LOCK(false),
    RECOVERY_READ(false),
    RECOVERY_SAVE(true),
    RECOVERY_COMPLETE(true);

    private final boolean write;

    PersistenceOperation(boolean write) {
        this.write = write;
    }

    boolean isWrite() {
        return write;
    }
}
