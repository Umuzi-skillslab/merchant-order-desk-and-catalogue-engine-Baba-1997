package com.paynestsystem.providers;

import com.paynestsystem.domain.Transaction;

public abstract class BasePaymentProvider implements PaymentProvider {

    private final boolean available;

    protected BasePaymentProvider() {
        this(true);
    }

    protected BasePaymentProvider(boolean available) {
        this.available = available;
    }

    @Override
    public boolean isAvailable() {
        return available;
    }

    @Override
    public boolean process(Transaction transaction) {
        if (transaction == null) {
            throw new IllegalArgumentException("Transaction cannot be null");
        }

        return isAvailable();
    }
}
