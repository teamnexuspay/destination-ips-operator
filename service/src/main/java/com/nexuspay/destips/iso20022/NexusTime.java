package com.nexuspay.destips.iso20022;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.regex.Pattern;

/**
 * Nexus timestamps: always UTC, millisecond precision, {@code YYYY-MM-DDThh:mm:ss.sssZ}.
 * On input a trailing {@code Z} or no suffix is accepted, with 0-3 fraction digits;
 * numeric offsets such as {@code +05:30} are rejected.
 */
public final class NexusTime {

    private static final DateTimeFormatter OUT = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS'Z'");
    private static final Pattern IN = Pattern.compile("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d{1,3})?Z?");

    private NexusTime() { }

    /** Formats an instant for a message, e.g. {@code 2026-11-28T11:15:04.120Z}. */
    public static String format(Instant instant) {
        return OUT.format(instant.truncatedTo(ChronoUnit.MILLIS).atOffset(ZoneOffset.UTC));
    }

    public static boolean isValid(String text) {
        return text != null && IN.matcher(text).matches() && parseOrNull(text) != null;
    }

    /** Parses a Nexus timestamp; throws {@link IllegalArgumentException} for offsets or bad formats. */
    public static Instant parse(String text) {
        Instant i = (text != null && IN.matcher(text).matches()) ? parseOrNull(text) : null;
        if (i == null) throw new IllegalArgumentException("Not a Nexus UTC timestamp: " + text);
        return i;
    }

    private static Instant parseOrNull(String text) {
        String local = text.endsWith("Z") ? text.substring(0, text.length() - 1) : text;
        try {
            return LocalDateTime.parse(local).toInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
