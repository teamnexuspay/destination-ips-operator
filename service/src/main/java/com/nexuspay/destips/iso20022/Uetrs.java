package com.nexuspay.destips.iso20022;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * UETR: the payment's UUID v4 (RFC 4122), lower case, unchanged end to end and repeated in every
 * pacs.002 and any return. On NexusPay it is also the ledger key for the payment.
 */
public final class Uetrs {

    private static final Pattern V4 =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");

    private Uetrs() { }

    public static String random() {
        return UUID.randomUUID().toString();
    }

    public static boolean isValid(String uetr) {
        return uetr != null && V4.matcher(uetr).matches();
    }
}
