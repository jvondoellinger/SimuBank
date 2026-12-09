package com.jvond.simubank.apis.users.configs;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

@Configuration(proxyBeanMethods = false)
public class UsersPersistenceConfiguration {
    @Bean(name = "usersPersistenceScheduler", destroyMethod = "dispose")
    Scheduler usersPersistenceScheduler(
            @Value("${users.persistence.max-concurrency:10}") int maxConcurrency,
            @Value("${users.persistence.queue-capacity:1000}") int queueCapacity) {
        return Schedulers.newBoundedElastic(maxConcurrency, queueCapacity, "users-jpa");
    }
}
