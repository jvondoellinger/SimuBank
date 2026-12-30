package com.jvond.simubank.infrastructure.jobs;

import com.jvond.simubank.shared.jobs.JobQueue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import java.time.Duration;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class RabbitJobQueueIT {
    @Test
    @EnabledIfEnvironmentVariable(named = "CLOUDAMQP_URL", matches = "amqps://.+")
    void cloudBrokerConfirmsRedeliveryAndVirtualThreadDrain() throws Exception {
        var settings = new JobQueueProperties(System.getenv("CLOUDAMQP_URL"),
            "simubank.integration." + UUID.randomUUID(), Duration.ofSeconds(10), Duration.ofSeconds(10),
            Duration.ofSeconds(90), Duration.ofSeconds(20));
        var queue = new RabbitJobQueue(settings);
        try {
            // Exercise isolated queues on the configured broker without touching application data.
            for (var kind : JobQueue.Kind.values()) {
                var empty = queue.drain(kind, 10, limit -> Flux.empty(), id -> Mono.just(false)).block();
                assertEquals(0, empty.scanned());
            }
            UUID retry = UUID.randomUUID(), success = UUID.randomUUID();
            var first = queue.drain(JobQueue.Kind.USER_DELETION, 10, limit -> Flux.just(retry, success), id -> {
                assertTrue(Thread.currentThread().isVirtual());
                return id.equals(retry)
                    ? Mono.error(new IllegalStateException("synthetic retry"))
                    : Mono.just(true);
            }).block();
            assertEquals(2, first.scanned());
            assertEquals(1, first.completed());
            assertEquals(1, first.failed());
            assertTrue(first.morePending());
            var second = queue.drain(JobQueue.Kind.USER_DELETION, 10, limit -> Flux.empty(), id -> {
                assertEquals(retry, id);
                return Mono.just(true);
            }).block();
            assertEquals(1, second.completed());
            assertFalse(second.morePending());
        } finally {
            queue.stop();
            var factory = new com.rabbitmq.client.ConnectionFactory();
            factory.setUri(settings.uri());
            factory.useSslProtocol(javax.net.ssl.SSLContext.getDefault());
            factory.enableHostnameVerification();
            try (var connection = factory.newConnection(); var channel = connection.createChannel()) {
                for (var kind : JobQueue.Kind.values()) {
                    String name = settings.prefix() + "."
                        + kind.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-') + ".v1";
                    channel.queueDelete(name);
                    channel.queueDelete(name + ".dead");
                }
            }
        }
    }
}
