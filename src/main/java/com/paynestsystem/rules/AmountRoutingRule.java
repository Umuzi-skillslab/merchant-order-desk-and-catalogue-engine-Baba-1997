package com.paynestsystem.rules;

import java.math.BigDecimal;

import com.paynestsystem.domain.Transaction;

public class AmountRoutingRule extends AbstractRoutingRule {

    private final String providerId;
    private final BigDecimal minimumInclusive;
    private final BigDecimal maximumExclusive;

    public AmountRoutingRule(
            int priority,
            String providerId,
            BigDecimal minimumInclusive,
            BigDecimal maximumExclusive) {

        super(priority);
        this.providerId = providerId;
        this.minimumInclusive = minimumInclusive;
        this.maximumExclusive = maximumExclusive;
    }

    public String providerId() {
        return providerId;
    }

    @Override
    public boolean matches(Transaction transaction) {
        BigDecimal amount = transaction.getAmount();

        return (minimumInclusive == null
                || amount.compareTo(minimumInclusive) >= 0)
                && (maximumExclusive == null
                        || amount.compareTo(maximumExclusive) < 0);
    }
}