package com.paynestsystem.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

class TransactionTest {

    @Test
    void createsValidTransaction() {
        BigDecimal amount = new BigDecimal("1500.00");
        String bank = "Capitec";
        Instant timestamp = Instant.EPOCH;

        Transaction transaction = new Transaction(
                amount,
                bank,
                timestamp);

        assertEquals(amount, transaction.getAmount());
        assertEquals(bank, transaction.getBank());
        assertEquals(timestamp, transaction.getTimestamp());
    }

    @Test
    void rejectsNegativeAmount() {
        assertThrows(IllegalArgumentException.class,
                () -> new Transaction(
                        new BigDecimal("-500.00"),
                        "Capitec",
                        Instant.EPOCH));
    }

    @Test
    void rejectsZeroAmount() {
        assertThrows(IllegalArgumentException.class,
                () -> new Transaction(
                        BigDecimal.ZERO,
                        "Capitec",
                        Instant.EPOCH));
    }

    @Test
    void rejectsNullAmount() {
        assertThrows(IllegalArgumentException.class,
                () -> new Transaction(
                        null,
                        "Capitec",
                        Instant.EPOCH));
    }

    @Test
    void rejectsNullBank() {
        assertThrows(IllegalArgumentException.class,
                () -> new Transaction(
                        new BigDecimal("500.00"),
                        null,
                        Instant.EPOCH));
    }

    @Test
    void rejectsEmptyBank() {
        assertThrows(IllegalArgumentException.class,
                () -> new Transaction(
                        new BigDecimal("500.00"),
                        "",
                        Instant.EPOCH));
    }

    @Test
    void rejectsBlankBank() {
        assertThrows(IllegalArgumentException.class,
                () -> new Transaction(
                        new BigDecimal("500.00"),
                        "   ",
                        Instant.EPOCH));
    }

    @Test
    void rejectsNullTimestamp() {
        assertThrows(IllegalArgumentException.class,
                () -> new Transaction(
                        new BigDecimal("500.00"),
                        "Capitec",
                        null));
    }

    @Test
    void acceptsUnsupportedBankForRoutingEvaluation() {
        Transaction transaction = new Transaction(
                new BigDecimal("1000.00"),
                "FNB",
                Instant.EPOCH);

        assertEquals("FNB", transaction.getBank());
    }
}