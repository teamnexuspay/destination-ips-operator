package com.nexuspay.destips.config;

import com.nexuspay.destips.iso20022.XsdValidator;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Shared Nexus contract beans. */
@Configuration(proxyBeanMethods = false)
public class ContractsConfig {

    /** Compiles the 17 Nexus XSDs once at startup; thread-safe, inject it where messages are checked. */
    @Bean
    XsdValidator xsdValidator() {
        return XsdValidator.load();
    }

    /** UTC time for Message IDs, timestamps and settlement dates; tests use a fixed clock. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
