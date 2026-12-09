package com.jvond.simubank.shared.configs;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * <p><strong>en-US:</strong> Registers the typed configuration consumed by the SimpleMail adapter.</p>
 * <p><strong>pt-BR:</strong> Registra a configuração tipada consumida pelo adapter SimpleMail.</p>
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SimpleMailProperties.class)
public class SimpleMailConfiguration { }
