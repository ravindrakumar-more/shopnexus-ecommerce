package com.shopnexus.order.internal;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/** Human-friendly, non-guessable order numbers: {@code SN} + yyMMdd + 6 random base-32 chars. */
final class OrderNumbers {

    private static final char[] ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyMMdd");

    private OrderNumbers() {
    }

    static String next() {
        var sb = new StringBuilder("SN").append(LocalDate.now(ZoneOffset.UTC).format(DAY));
        for (int i = 0; i < 6; i++) sb.append(ALPHABET[RANDOM.nextInt(ALPHABET.length)]);
        return sb.toString();
    }
}
