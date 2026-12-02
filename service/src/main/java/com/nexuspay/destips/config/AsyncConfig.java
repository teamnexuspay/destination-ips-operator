package com.nexuspay.destips.config;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Messages are answered 202 at once and processed on virtual threads (tests use a direct executor). */
@Configuration(proxyBeanMethods = false)
public class AsyncConfig {

    @Bean(destroyMethod = "")
    Executor processing() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
