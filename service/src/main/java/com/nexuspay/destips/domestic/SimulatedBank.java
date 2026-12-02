package com.nexuspay.destips.domestic;

import com.nexuspay.destips.config.DestIpsProperties;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * The prototype's stand-in for the country's proxy directory (PDO) and for PSPs that have no URL: the recipient
 * accounts and proxies in {@code nexuspay.simulation.accounts}.
 */
@Component
public class SimulatedBank {

    private final List<DestIpsProperties.Account> accounts;

    public SimulatedBank(DestIpsProperties properties) {
        this.accounts = properties.simulation().accounts();
    }

    /** Proxy resolution: proxy type (e.g. MBNO) and value, compared without spaces or dashes. */
    public Optional<DestIpsProperties.Account> byProxy(String type, String proxy) {
        if (type == null || proxy == null) {
            return Optional.empty();
        }
        String wanted = normalise(proxy);
        return accounts.stream().filter(a -> type.equals(a.proxyType()) && a.proxy() != null && normalise(a.proxy()).equals(wanted)).findFirst();
    }

    /** Account verification, or a PSP's account check: the account at that PSP (any PSP when {@code psp} is null). */
    public Optional<DestIpsProperties.Account> byAccount(String psp, String account) {
        if (account == null) {
            return Optional.empty();
        }
        return accounts.stream().filter(a -> account.equals(a.account()) && (psp == null || psp.equals(a.psp()))).findFirst();
    }

    /** The name the Sender may see: the account's display name, or the name masked as in the spec ("W** L***"). */
    public static String displayName(DestIpsProperties.Account a) {
        if (a.displayName() != null && !a.displayName().isBlank()) {
            return a.displayName();
        }
        return mask(a.name());
    }

    public static String mask(String name) {
        StringBuilder out = new StringBuilder();
        for (String word : name.trim().split("\\s+")) {
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(word.charAt(0)).append("*".repeat(Math.max(1, word.length() - 1)));
        }
        return out.toString();
    }

    private static String normalise(String proxy) {
        return proxy.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }
}
