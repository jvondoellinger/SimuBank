package com.jvond.simubank.infrastructure.jobs;
import com.jvond.simubank.shared.observability.OperationTelemetry;

import com.jvond.simubank.shared.jobs.JobQueue;
import com.rabbitmq.client.*;
import org.slf4j.*;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import reactor.core.publisher.*;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import jakarta.annotation.PreDestroy;
import javax.net.ssl.SSLContext;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

@Component
@EnableConfigurationProperties(JobQueueProperties.class)
final class RabbitJobQueue implements JobQueue {
    private static final Logger LOG = LoggerFactory.getLogger(RabbitJobQueue.class);
    private final JobQueueProperties settings;
    private final ConnectionFactory factory = new ConnectionFactory();
    private final ExecutorService virtualThreads = Executors.newVirtualThreadPerTaskExecutor();
    private final Scheduler worker = Schedulers.fromExecutorService(virtualThreads);
    private final Map<Kind, Semaphore> gates = Map.of(Kind.USER_DELETION, new Semaphore(1), Kind.SCHEDULED_PAYMENT,
        new Semaphore(1));

    RabbitJobQueue(JobQueueProperties settings) throws Exception {
        this.settings = settings;
        URI uri = URI.create(settings.uri());
        factory.setUri(uri);
        if ("amqps".equals(uri.getScheme())) {
            factory.useSslProtocol(SSLContext.getDefault());
            factory.enableHostnameVerification();
        } else if (!Set.of("localhost", "127.0.0.1", "::1", "[::1]").contains(uri.getHost())) {
            throw new IllegalArgumentException("CloudAMQP requires AMQPS.");
        }
        factory.setConnectionTimeout(Math.toIntExact(settings.connectTimeout().toMillis()));
        factory.setHandshakeTimeout(Math.toIntExact(settings.connectTimeout().toMillis()));
        factory.setChannelRpcTimeout(Math.toIntExact(settings.confirmTimeout().toMillis()));
        factory.setAutomaticRecoveryEnabled(false);
        factory.setSharedExecutor(virtualThreads);
        factory.setThreadFactory(Thread.ofVirtual().factory());
    }

    @Override
    public Mono<DrainResult> drain(
        Kind kind,
        int limit,
        IntFunction<Flux<UUID>> eligible,
        Function<UUID, Mono<Boolean>> handler) {
        if (limit < 1 || limit > 500)
            return Mono.error(new IllegalArgumentException("Invalid job batch size."));
        return OperationTelemetry.measure("cloudamqp", kind.name(),
            () -> Mono.fromCallable(() -> run(kind, limit, eligible, handler)).subscribeOn(worker));
    }

    private DrainResult run(
        Kind kind,
        int limit,
        IntFunction<Flux<UUID>> eligible,
        Function<UUID, Mono<Boolean>> handler) throws Exception {
        Semaphore gate = gates.get(kind);
        if (!gate.tryAcquire())
            return new DrainResult(0, 0, 0, 0, true);
        String queue = queueName(kind);
        Instant deadline = Instant.now().plus(settings.runTimeout());
        int scanned = 0, completed = 0, skipped = 0, failed = 0;
        boolean seeded = false;
        List<Long> retryTags = new ArrayList<>();
        Set<UUID> attempted = new HashSet<>();
        try (Connection connection = factory.newConnection("simubank-job-" + kind.name());
            Channel channel = connection.createChannel()) {
            declare(channel, queue);
            channel.confirmSelect();
            while (scanned < limit && Instant.now().isBefore(deadline)) {
                GetResponse delivery = channel.basicGet(queue, false);
                if (delivery == null) {
                    if (seeded)
                        break;
                    seeded = true;
                    int remaining = limit - scanned;
                    List<UUID> references = eligible.apply(limit)
                        .filter(reference -> !attempted.contains(reference))
                        .take(remaining)
                        .collectList()
                        .block(remainingTime(deadline));
                    if (references == null || references.isEmpty())
                        break;
                    for (UUID reference : references) {
                        channel.basicPublish("", queue, true,
                            new AMQP.BasicProperties.Builder().deliveryMode(2)
                                .contentType("text/plain")
                                .messageId(reference.toString())
                                .build(),
                            reference.toString().getBytes(StandardCharsets.US_ASCII));
                    }
                    channel.waitForConfirmsOrDie(Math.max(1,
                        Math.min(settings.confirmTimeout().toMillis(), remainingTime(deadline).toMillis())));
                    continue;
                }
                scanned++;
                long tag = delivery.getEnvelope().getDeliveryTag();
                UUID reference;
                try {
                    reference = UUID.fromString(new String(delivery.getBody(), StandardCharsets.US_ASCII));
                } catch (IllegalArgumentException invalid) {
                    channel.basicReject(tag, false);
                    failed++;
                    continue;
                }
                try {
                    attempted.add(reference);
                    Boolean changed = handler.apply(reference).block(remainingTime(deadline));
                    channel.basicAck(tag, false);
                    if (Boolean.TRUE.equals(changed))
                        completed++;
                    else
                        skipped++;
                } catch (RuntimeException failure) {
                    retryTags.add(tag);
                    failed++;
                    LOG.warn("Job attempt failed kind={} errorType={}", kind, failure.getClass().getSimpleName());
                }
            }
            // Requeue after the pass so a failing item cannot monopolize the worker.
            for (Long tag : retryTags)
                channel.basicNack(tag, false, true);
            boolean pending = channel.queueDeclarePassive(queue).getMessageCount() > 0
                || !Instant.now().isBefore(deadline);
            if (!pending && (scanned == limit || !seeded)) {
                pending = Boolean.TRUE.equals(eligible.apply(1).hasElements().block(remainingTime(deadline)));
            }
            LOG.info("Job drain kind={} scanned={} completed={} skipped={} failed={} pending={}", kind, scanned,
                completed, skipped, failed, pending);
            return new DrainResult(scanned, completed, skipped, failed, pending);
        } finally {
            gate.release();
        }
    }

    private Duration remainingTime(Instant deadline) {
        Duration remaining = Duration.between(Instant.now(), deadline);
        if (remaining.isZero() || remaining.isNegative())
            throw new IllegalStateException("JOB_RUN_DEADLINE_EXCEEDED");
        return remaining.compareTo(settings.itemTimeout()) < 0 ? remaining : settings.itemTimeout();
    }

    private String queueName(Kind kind) {
        return settings.prefix() + "." + kind.name().toLowerCase(Locale.ROOT).replace('_', '-') + ".v1";
    }

    private void declare(Channel channel, String queue) throws java.io.IOException {
        String dead = queue + ".dead";
        channel.queueDeclare(dead, true, false, false, Map.of());
        channel.queueDeclare(queue, true, false, false,
            Map.of("x-dead-letter-exchange", "", "x-dead-letter-routing-key", dead));
    }

    @PreDestroy
    void stop() {
        worker.dispose();
        virtualThreads.shutdown();
    }
}
