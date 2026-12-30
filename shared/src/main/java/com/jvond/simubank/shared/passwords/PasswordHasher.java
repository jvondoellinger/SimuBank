package com.jvond.simubank.shared.passwords;

import reactor.core.publisher.Mono;

/**
 * <p><strong>en-US:</strong> One-way password hashing and verification. Callers own the input
 * array and must retain it unchanged until completion, then clear it. No password policy is enforced.</p>
 * <p><strong>pt-BR:</strong> Hash unidirecional e verificação de senhas. O chamador controla o array
 * de entrada, deve mantê-lo inalterado até a conclusão e depois limpá-lo. Não aplica política de senhas.</p>
 */
public interface PasswordHasher {
    Mono<String> hash(char[] password);

    Mono<Boolean> matches(char[] password, String encodedHash);
}
