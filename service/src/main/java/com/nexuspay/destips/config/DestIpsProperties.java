package com.nexuspay.destips.config;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of this Destination IPS operator ({@code nexuspay.*} in application.yaml).
 *
 * @param operatorBic    this operator's BIC (the Assignee of acmt.023, sender of pacs.002 and acmt.024)
 * @param clearingSystem the domestic clearing system code a pacs.008 must carry (FST for Singapore FAST)
 * @param currency       the settlement currency
 * @param gateway        the NexusPay destination gateway
 * @param sap            the Destination SAP; no URL: simulated here
 * @param pspTimeout     how long a Destination PSP has to accept a payment
 * @param psps           Destination PSP BIC to URL; an empty URL means the PSP is simulated here
 * @param simulation     prototype data for the simulated SAP, PSPs and proxy directory
 */
@ConfigurationProperties("nexuspay")
public record DestIpsProperties(String operatorBic, String clearingSystem, String currency, Gateway gateway, Sap sap,
                                Duration pspTimeout, Map<String, String> psps, Simulation simulation) {

    public DestIpsProperties {
        psps = psps == null ? Map.of() : Map.copyOf(psps);
        simulation = simulation == null ? new Simulation(Map.of(), List.of()) : simulation;
        pspTimeout = pspTimeout == null ? Duration.ofSeconds(10) : pspTimeout;
    }

    /** The NexusPay gateway: plain HTTP for the prototype, mTLS when {@code sslBundle} names a bundle. */
    public record Gateway(URI baseUrl, String sslBundle, Duration timeout, int retries) {
        public Gateway {
            timeout = timeout == null ? Duration.ofSeconds(5) : timeout;
        }

        public boolean configured() {
            return baseUrl != null && !baseUrl.toString().isBlank();
        }
    }

    public record Sap(String bic, String url, Duration timeout) {
        public Sap {
            timeout = timeout == null ? Duration.ofSeconds(5) : timeout;
        }

        public boolean simulated() {
            return url == null || url.isBlank();
        }
    }

    /** A PSP's URL, or empty when it is simulated (unknown PSPs are not members). */
    public String pspUrl(String bic) {
        String url = psps.get(bic);
        return url == null ? "" : url.trim();
    }

    public boolean isMember(String bic) {
        return psps.containsKey(bic);
    }

    /** Prototype data: FX provider balances at the simulated SAP, and the simulated PSPs' accounts and proxies. */
    public record Simulation(Map<String, BigDecimal> fxpAccounts, List<Account> accounts) {
        public Simulation {
            fxpAccounts = fxpAccounts == null ? Map.of() : Map.copyOf(fxpAccounts);
            accounts = accounts == null ? List.of() : List.copyOf(accounts);
        }
    }

    /**
     * A recipient's account at a simulated PSP.
     *
     * @param displayName what the Sender may see; empty: masked from the name (spec: "W** L***")
     * @param status      OPEN (default) or CLOSED
     */
    public record Account(String psp, String account, String name, String displayName, String proxyType, String proxy, String status) {
        public boolean open() {
            return status == null || status.isBlank() || "OPEN".equalsIgnoreCase(status);
        }
    }
}
