package com.jvond.simubank.apis.clients.adapters;
import com.jvond.simubank.shared.observability.OperationTelemetry;

import com.jvond.simubank.apis.clients.domain.ports.AddressValidator;
import com.jvond.simubank.apis.clients.domain.valueobjects.Address;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import java.text.Normalizer;
import java.time.Duration;
import java.util.Locale;

@Component
final class ViaCepAddressValidator implements AddressValidator {
    private final WebClient web;
    private final Duration timeout;

    ViaCepAddressValidator(
        @Value("${banking.clients.viacep.base-url:https://viacep.com.br}") String baseUrl,
        @Value("${banking.clients.viacep.timeout:5s}") Duration timeout) {
        this.web = WebClient.builder().baseUrl(baseUrl).build();
        this.timeout = timeout;
    }

    @Override
    public Mono<Void> validate(Address address) {
        return OperationTelemetry.measure("viacep", "validate",
            () -> web.get()
                .uri("/ws/{cep}/json/", address.postalCode())
                .retrieve()
                .bodyToMono(PostalResult.class)
                .timeout(timeout)
                .onErrorMap(error -> new IllegalStateException("ADDRESS_VALIDATION_UNAVAILABLE"))
                .switchIfEmpty(Mono.error(new IllegalStateException("ADDRESS_VALIDATION_UNAVAILABLE")))
                .flatMap(result -> {
                    if (Boolean.TRUE.equals(result.erro()) || !matches(address.city(), result.localidade())
                        || !matches(address.state(), result.uf())
                        || !optionalMatch(address.street(), result.logradouro())
                        || !optionalMatch(address.neighborhood(), result.bairro()) || result.cep() == null
                        || !result.cep().replace("-", "").equals(address.postalCode())) {
                        return Mono.error(new IllegalArgumentException("ADDRESS_NOT_VALIDATED"));
                    }
                    return Mono.empty();
                }));
    }

    private boolean optionalMatch(String expected, String provided) {
        return provided == null || provided.isBlank() || matches(expected, provided);
    }

    private boolean matches(String left, String right) {
        return right != null && normalize(left).equals(normalize(right));
    }

    private String normalize(String input) {
        return Normalizer.normalize(input.strip(), Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "")
            .replaceAll("\\s+", " ")
            .toLowerCase(Locale.ROOT);
    }

    record PostalResult(String cep, String logradouro, String bairro, String localidade, String uf, Boolean erro) {
    }
}
