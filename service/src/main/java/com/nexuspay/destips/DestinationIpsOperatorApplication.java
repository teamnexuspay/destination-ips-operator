package com.nexuspay.destips;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Destination IPS operator: NexusPay participant service. See the repository README for its role and flows. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class DestinationIpsOperatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(DestinationIpsOperatorApplication.class, args);
    }
}
