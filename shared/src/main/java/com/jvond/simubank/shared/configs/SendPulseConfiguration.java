package com.jvond.simubank.shared.configs;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import java.nio.charset.StandardCharsets;

/**
 * <p><strong>en-US:</strong> Configures authenticated SMTP and bounded workers for blocking mail I/O.</p>
 * <p><strong>pt-BR:</strong> Configura SMTP autenticado e workers limitados para o I/O bloqueante de e-mail.</p>
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "shared.email.sendpulse.transport", havingValue = "smtp", matchIfMissing = true)
@EnableConfigurationProperties(SendPulseProperties.class)
public class SendPulseConfiguration {
    @Bean
    JavaMailSenderImpl sendPulseMailSender(SendPulseProperties settings) {
        var sender = new JavaMailSenderImpl();
        sender.setHost(settings.host());
        sender.setPort(settings.port());
        sender.setUsername(settings.username());
        sender.setPassword(settings.password());
        sender.setDefaultEncoding(StandardCharsets.UTF_8.name());
        var properties = sender.getJavaMailProperties();
        properties.setProperty("mail.smtp.auth", "true");
        properties.setProperty("mail.smtp.starttls.enable",
            String.valueOf(settings.security() == SendPulseProperties.Security.STARTTLS));
        properties.setProperty("mail.smtp.starttls.required",
            String.valueOf(settings.security() == SendPulseProperties.Security.STARTTLS));
        properties.setProperty("mail.smtp.ssl.enable",
            String.valueOf(settings.security() == SendPulseProperties.Security.TLS));
        properties.setProperty("mail.smtp.ssl.checkserveridentity", "true");
        properties.setProperty("mail.smtp.ssl.protocols", "TLSv1.2 TLSv1.3");
        String timeout = String.valueOf(settings.socketTimeout().toMillis());
        properties.setProperty("mail.smtp.connectiontimeout", timeout);
        properties.setProperty("mail.smtp.timeout", timeout);
        properties.setProperty("mail.smtp.writetimeout", timeout);
        properties.setProperty("mail.debug", "false");
        properties.setProperty("mail.debug.auth", "false");
        sender.getSession().setDebug(false);
        return sender;
    }

    @Bean(name = "sendPulseMailScheduler", destroyMethod = "dispose")
    Scheduler sendPulseMailScheduler(SendPulseProperties settings) {
        return Schedulers.newBoundedElastic(settings.maxConcurrency(), settings.queueCapacity(), "sendpulse-smtp");
    }
}
