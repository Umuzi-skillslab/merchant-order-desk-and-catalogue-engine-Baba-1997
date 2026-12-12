package com.paynestsystem.rules;

import java.util.Map;
import java.util.Set;

import com.paynestsystem.domain.Transaction;

public class BankSupportRule extends AbstractRoutingRule {

    private final Map<String, Set<String>> supportedBanksByProvider;

    public BankSupportRule(
            int priority,
            Map<String, Set<String>> supportedBanksByProvider) {

        super(priority);
        this.supportedBanksByProvider = Map.copyOf(supportedBanksByProvider);
    }

    @Override
    public boolean matches(Transaction transaction) {
        return supportedBanksByProvider.values().stream()
                .anyMatch(supportedBanks -> supportedBanks.contains(transaction.getBank()));
    }

    public boolean supportsBank(String providerId, String bank) {
        return supportedBanksByProvider
                .getOrDefault(providerId, Set.of())
                .contains(bank);
    }
}