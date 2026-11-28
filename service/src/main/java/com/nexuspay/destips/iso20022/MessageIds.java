package com.nexuspay.destips.iso20022;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds and checks the 35-character Nexus Message ID:
 * {@code YYYYMMDD} + {@code NX} + type (4) + purpose (1) + sender sequence (8) + sender ID (11) + {@code X}.
 * Example: {@code 20261128NXPS08100000001SIPSDEFFXXXX}. The date must be today or yesterday (UTC)
 * and the ID unique per sender; Nexus rejects anything else.
 */
public final class MessageIds {

    /** The purpose digit after the type. */
    public enum Purpose {
        /** {@code 1}: default, and proxy resolution for acmt.023/acmt.024. */
        DEFAULT('1'),
        /** {@code 2}: account verification for acmt.023/acmt.024. */
        ACCOUNT_VERIFICATION('2');

        private final char digit;

        Purpose(char digit) { this.digit = digit; }

        public char digit() { return digit; }
    }

    public static final int LENGTH = 35;
    private static final long MAX_SEQUENCE = 99_999_999L;
    private static final DateTimeFormatter DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final Pattern FORMAT = Pattern.compile(
            "(\\d{8})NX(PS08|PS02|PS28|AC23|AC24|CA54|CA56|CA29)([12])([A-Za-z0-9]{8})([A-Z0-9]{11})X");
    private static final Pattern SENDER = Pattern.compile("[A-Z0-9]{11}");

    private MessageIds() { }

    /**
     * Builds a Message ID.
     *
     * @param date     business date in UTC
     * @param message  the message profile; must have an ID type (admi messages do not)
     * @param purpose  purpose digit
     * @param sequence sender's sequence number, 0 to 99,999,999, zero-padded to 8 digits
     * @param senderId BIC-11 or Nexus-assigned 11-character ID of the sender
     */
    public static String build(LocalDate date, NexusMessage message, Purpose purpose, long sequence, String senderId) {
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(purpose, "purpose");
        String type = message.idType().orElseThrow(
                () -> new IllegalArgumentException(message.messageName() + " has no Message ID type"));
        if (sequence < 0 || sequence > MAX_SEQUENCE) {
            throw new IllegalArgumentException("sequence must be 0.." + MAX_SEQUENCE + ": " + sequence);
        }
        if (senderId == null || !SENDER.matcher(senderId).matches()) {
            throw new IllegalArgumentException("senderId must be 11 upper-case letters or digits: " + senderId);
        }
        return DATE.format(date) + "NX" + type + purpose.digit() + "%08d".formatted(sequence) + senderId + "X";
    }

    /** Builds a Message ID dated today in UTC. */
    public static String build(Clock clock, NexusMessage message, Purpose purpose, long sequence, String senderId) {
        return build(LocalDate.now(clock.withZone(ZoneOffset.UTC)), message, purpose, sequence, senderId);
    }

    /** True if the ID has the Nexus format (it does not check the date window or uniqueness). */
    public static boolean isWellFormed(String id) {
        return parse(id) != null;
    }

    /** True if the ID is well formed and dated today or yesterday in UTC. */
    public static boolean isAcceptable(String id, Clock clock) {
        Parts p = parse(id);
        if (p == null) return false;
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        return p.date().equals(today) || p.date().equals(today.minusDays(1));
    }

    /** The parts of a well-formed ID, or {@code null}. */
    public static Parts parse(String id) {
        if (id == null || id.length() != LENGTH) return null;
        Matcher m = FORMAT.matcher(id);
        if (!m.matches()) return null;
        try {
            LocalDate date = LocalDate.parse(m.group(1), DATE);
            return new Parts(date, m.group(2), m.group(3).charAt(0), m.group(4), m.group(5));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** Parsed Message ID. */
    public record Parts(LocalDate date, String type, char purpose, String sequence, String senderId) { }
}
