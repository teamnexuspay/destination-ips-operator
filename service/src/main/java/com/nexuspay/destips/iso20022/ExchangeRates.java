package com.nexuspay.destips.iso20022;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.regex.Pattern;

/**
 * Exchange-rate and amount rules from the Nexus Message Specifications.
 *
 * <p>{@code PreAgrdXchgRate} must have <b>exactly 8 decimals</b>, as the workbook says. The XSD type
 * {@code BaseOneRate} is looser (up to 10 decimals), so a 9- or 10-decimal rate passes the XSD
 * but Nexus rejects it at runtime with {@code admi.002 FF02}. Check it here before sending.
 *
 * <p>The destination amount is source amount x rate, rounded half-up to the currency's decimals:
 * EUR 98.50 x 1.37740000 = SGD 135.67.
 */
public final class ExchangeRates {

    public static final int RATE_DECIMALS = 8;
    private static final Pattern EIGHT_DECIMALS = Pattern.compile("\\d+\\.\\d{8}");

    private ExchangeRates() { }

    /** True if the text is a rate with exactly 8 decimals, e.g. {@code 1.37740000}. */
    public static boolean isValidRate(String rate) {
        return rate != null && EIGHT_DECIMALS.matcher(rate).matches() && new BigDecimal(rate).signum() > 0;
    }

    /**
     * Formats a rate for {@code PreAgrdXchgRate} with exactly 8 decimals.
     *
     * @throws ArithmeticException if the rate has non-zero digits past the 8th decimal
     *         (round it where the quote is made, never silently here)
     */
    public static String format(BigDecimal rate) {
        if (rate.signum() <= 0) throw new IllegalArgumentException("rate must be positive: " + rate);
        return rate.setScale(RATE_DECIMALS, RoundingMode.UNNECESSARY).toPlainString();
    }

    /** Destination amount = source amount x rate, ROUND_HALF_UP to the destination currency's decimals. */
    public static BigDecimal destinationAmount(BigDecimal sourceAmount, BigDecimal rate, Currency destination) {
        return destinationAmount(sourceAmount, rate, destination.getDefaultFractionDigits());
    }

    public static BigDecimal destinationAmount(BigDecimal sourceAmount, BigDecimal rate, int currencyDecimals) {
        if (sourceAmount.signum() <= 0) throw new IllegalArgumentException("amount must be positive: " + sourceAmount);
        return sourceAmount.multiply(rate).setScale(currencyDecimals, RoundingMode.HALF_UP);
    }
}
