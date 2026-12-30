package com.jvond.simubank.shared.adapters.passwords.argon2;
import com.jvond.simubank.shared.observability.OperationTelemetry;

import com.jvond.simubank.shared.configs.PasswordHashingProperties;
import com.jvond.simubank.shared.exceptions.PasswordHashingException;
import com.jvond.simubank.shared.passwords.PasswordHasher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;
import reactor.core.scheduler.Scheduler;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * <p><strong>en-US:</strong> Argon2id over a pepper-keyed HMAC-SHA-256 prehash, with a fresh
 * salt per hash and bounded execution outside reactive event threads.</p>
 * <p><strong>pt-BR:</strong> Argon2id sobre pré-hash HMAC-SHA-256 com pepper como chave,
 * salt novo por hash e execução limitada fora das threads de eventos reativos.</p>
 */
@Component
public final class Argon2idPasswordHasher implements PasswordHasher {
    public static final String SCHEME = "{argon2id-hmac-sha256-v1}";
    private static final Pattern PHC = Pattern.compile(
        "\\$argon2id\\$v=19\\$m=([1-9][0-9]{0,5}),t=([1-9][0-9]?),p=([1-9])\\$([A-Za-z0-9+/]{22,86})\\$([A-Za-z0-9+/]{43,86})");
    private static final Logger LOG = LoggerFactory.getLogger(Argon2idPasswordHasher.class);
    private final PasswordHashingProperties properties;
    private final Argon2PasswordEncoder encoder;
    private final byte[] pepper;
    private final Scheduler scheduler;

    public Argon2idPasswordHasher(
        PasswordHashingProperties properties,
        @Qualifier("passwordHashingScheduler") Scheduler scheduler) {
        this.properties = properties;
        this.scheduler = scheduler;
        this.pepper = Base64.getDecoder().decode(properties.pepper());
        this.encoder = new Argon2PasswordEncoder(properties.saltLength(), properties.hashLength(),
            properties.parallelism(), properties.memoryKiB(), properties.iterations());
    }

    @Override
    public Mono<String> hash(char[] password) {
        return execute(Operation.HASH, () -> withPepper(password, value -> SCHEME + encoder.encode(value)));
    }

    @Override
    public Mono<Boolean> matches(char[] password, String encodedHash) {
        return execute(Operation.VERIFY, () -> {
            if (!isSupportedHash(encodedHash)) {
                return false;
            }
            return withPepper(password, value -> encoder.matches(value, encodedHash.substring(SCHEME.length())));
        });
    }

    private <T> T withPepper(char[] password, Function<String, T> action) {
        if (password == null) {
            throw new IllegalArgumentException("Password is required.");
        }
        char[] copy = password.clone();
        ByteBuffer encoded = null;
        byte[] digest = null;
        try {
            encoded = StandardCharsets.UTF_8.newEncoder().encode(CharBuffer.wrap(copy));
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(pepper, "HmacSHA256"));
            mac.update(encoded);
            digest = mac.doFinal();
            return action.apply(Base64.getEncoder().encodeToString(digest));
        } catch (java.security.GeneralSecurityException | java.nio.charset.CharacterCodingException error) {
            throw new PasswordHashingException();
        } finally {
            Arrays.fill(copy, '\0');
            if (encoded != null && encoded.hasArray()) {
                Arrays.fill(encoded.array(), (byte) 0);
            }
            if (digest != null) {
                Arrays.fill(digest, (byte) 0);
            }
        }
    }

    private boolean isSupportedHash(String encodedHash) {
        if (encodedHash == null || encodedHash.length() > 512 || !encodedHash.startsWith(SCHEME)) {
            return false;
        }
        var match = PHC.matcher(encodedHash.substring(SCHEME.length()));
        if (!match.matches()) {
            return false;
        }
        int memory = Integer.parseInt(match.group(1));
        int iterations = Integer.parseInt(match.group(2));
        int parallelism = Integer.parseInt(match.group(3));
        if (memory < 8 * parallelism || memory > properties.verificationMaxMemoryKiB()
            || iterations > properties.verificationMaxIterations()
            || parallelism > properties.verificationMaxParallelism()) {
            return false;
        }
        try {
            int saltLength = Base64.getDecoder().decode(match.group(4)).length;
            int hashLength = Base64.getDecoder().decode(match.group(5)).length;
            return saltLength >= 16 && saltLength <= 64 && hashLength >= 32 && hashLength <= 64;
        } catch (IllegalArgumentException error) {
            return false;
        }
    }

    private enum Operation {
        HASH, VERIFY
    }

    private <T> Mono<T> execute(Operation operation, Supplier<T> action) {
        return OperationTelemetry.measure("password", operation.name(), () -> Mono.defer(() -> {
            UUID operationId = UUID.randomUUID();
            LOG.info("Password hashing operation={} operationId={} outcome=started", operation, operationId);
            return Mono.fromCallable(action::get)
                .subscribeOn(scheduler)
                .doOnSuccess(value -> LOG.info("Password hashing operation={} operationId={} outcome={}",
                    operation, operationId, Boolean.FALSE.equals(value) ? "not_matched" : "completed"))
                .onErrorMap(error -> {
                    LOG.error("Password hashing operation={} operationId={} outcome=failed errorType={}",
                        operation, operationId, error.getClass().getName());
                    return new PasswordHashingException();
                })
                .doFinally(signal -> {
                    if (signal == SignalType.CANCEL) {
                        LOG.warn(
                            "Password hashing operation={} operationId={} outcome=cancelled detail=In-flight_hashing_may_still_complete",
                            operation, operationId);
                    }
                });
        }));
    }
}
