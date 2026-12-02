package com.nexuspay.destips.iso20022;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;

/**
 * Builds the 35-character acmt.023 Verification ID ({@code Vrfctn/Id}):
 * {@code YYYYMMDD} + sending IPSO ID (11) + sending PSP ID (11) + sequence (5).
 * It must be unique across the network and comes back as {@code OrgnlId} in the acmt.024.
 */
public final class VerificationIds {

    private static final Pattern ID11 = Pattern.compile("[A-Z0-9]{11}");
    private static final Pattern FORMAT = Pattern.compile("\\d{8}[A-Z0-9]{11}[A-Z0-9]{11}\\d{5}");

    private VerificationIds() { }

    public static String build(LocalDate date, String ipsoId, String pspId, int sequence) {
        if (ipsoId == null || !ID11.matcher(ipsoId).matches()) {
            throw new IllegalArgumentException("ipsoId must be 11 upper-case letters or digits: " + ipsoId);
        }
        if (pspId == null || !ID11.matcher(pspId).matches()) {
            throw new IllegalArgumentException("pspId must be 11 upper-case letters or digits: " + pspId);
        }
        if (sequence < 0 || sequence > 99_999) {
            throw new IllegalArgumentException("sequence must be 0..99999: " + sequence);
        }
        return DateTimeFormatter.BASIC_ISO_DATE.format(date) + ipsoId + pspId + "%05d".formatted(sequence);
    }

    public static boolean isWellFormed(String id) {
        return id != null && FORMAT.matcher(id).matches();
    }
}
