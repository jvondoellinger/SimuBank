package com.jvond.simubank.shared.configs;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

/**
 * <p><strong>en-US:</strong> Registers typed password configuration and a bounded worker for expensive hashing.</p>
 * <p><strong>pt-BR:</strong> Registra configuração tipada de senhas e execução limitada para o hash custoso.</p>
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PasswordHashingProperties.class)
public class PasswordHashingConfiguration {
    @Bean(name = "passwordHashingScheduler", destroyMethod = "dispose")
    Scheduler passwordHashingScheduler(PasswordHashingProperties properties) {
        return Schedulers.newBoundedElastic(properties.maxConcurrency(), properties.queueCapacity(),
            "password-hashing");
    }
}
