package com.paynestsystem.risk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.paynestsystem.config.RoutingConfig;
import com.paynestsystem.domain.Transaction;

class BasicRiskEvaluatorTest {

    private final BasicRiskEvaluator evaluator = new BasicRiskEvaluator(new RoutingConfig());

    @Test
    void returnsLowJustBelowMediumThreshold() {
        assertEquals(RiskLevel.LOW, evaluateAmount("4999.99"));
    }

    @Test
    void returnsMediumAtMediumThreshold() {
        assertEquals(RiskLevel.MEDIUM, evaluateAmount("5000.00"));
    }

    @Test
    void returnsMediumJustBelowHighThreshold() {
        assertEquals(RiskLevel.MEDIUM, evaluateAmount("9999.99"));
    }

    @Test
    void returnsHighAtHighThreshold() {
        assertEquals(RiskLevel.HIGH, evaluateAmount("10000.00"));
    }

    @Test
    void rejectsMediumThresholdHigherThanHighThreshold() {
        RoutingConfig config = new RoutingConfig();

        config.setThresholds(Map.of(
                "mediumRiskMinimumAmount", new BigDecimal("15000.00"),
                "highRiskMinimumAmount", new BigDecimal("10000.00")));

        assertThrows(IllegalArgumentException.class,
                () -> new BasicRiskEvaluator(config));
    }

    @Test
    void rejectsEqualRiskThresholds() {
        RoutingConfig config = new RoutingConfig();

        config.setThresholds(Map.of(
                "mediumRiskMinimumAmount", new BigDecimal("10000.00"),
                "highRiskMinimumAmount", new BigDecimal("10000.00")));

        assertThrows(IllegalArgumentException.class,
                () -> new BasicRiskEvaluator(config));
    }

    private RiskLevel evaluateAmount(String amount) {
        Transaction transaction = new Transaction(
                new BigDecimal(amount),
                "Capitec",
                Instant.EPOCH);

        return evaluator.evaluate(transaction);
    }
}