package com.jvond.simubank.apis.users.configs;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

@Configuration(proxyBeanMethods = false)
public class UsersMailConfiguration {
    @Bean(name = "usersMailScheduler", destroyMethod = "dispose")
    Scheduler usersMailScheduler() { return Schedulers.newBoundedElastic(4, 100, "users-mail"); }
}
