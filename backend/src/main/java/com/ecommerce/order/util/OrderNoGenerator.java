package com.ecommerce.order.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicInteger;

public class OrderNoGenerator {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final int MAX_SEQUENCE = 999999;

    private static final AtomicInteger SEQUENCE = new AtomicInteger(0);

    private static String lastTimestamp = "";

    private OrderNoGenerator() {
    }

    public static synchronized String generate() {
        String timestamp = LocalDateTime.now().format(FORMATTER);

        if (!timestamp.equals(lastTimestamp)) {
            lastTimestamp = timestamp;
            SEQUENCE.set(0);
        }

        int seq = SEQUENCE.incrementAndGet();
        if (seq > MAX_SEQUENCE) {
            seq = 1;
            SEQUENCE.set(1);
        }

        return timestamp + String.format("%06d", seq);
    }
}
