package com.paynestsystem.rules;

import java.util.Map;

import com.paynestsystem.domain.Transaction;

public class FallbackRule extends AbstractRoutingRule {

    private final BankSupportRule bankSupportRule;
    private final Map<String, String> backupProviderByPreferredId;

    public FallbackRule(
            int priority,
            BankSupportRule bankSupportRule,
            Map<String, String> backupProviderByPreferredId) {

        super(priority);
        this.bankSupportRule = bankSupportRule;
        this.backupProviderByPreferredId = Map.copyOf(backupProviderByPreferredId);
    }

    @Override
    public boolean matches(Transaction transaction) {
        return backupProviderByPreferredId.keySet().stream()
                .anyMatch(preferredId -> backupProviderId(preferredId, transaction) != null);
    }

    public String configuredBackupProviderId(String preferredProviderId) {
        return backupProviderByPreferredId.get(preferredProviderId);
    }

    public String backupProviderId(
            String preferredProviderId,
            Transaction transaction) {

        String backupId = configuredBackupProviderId(preferredProviderId);

        if (backupId == null) {
            return null;
        }

        if (!bankSupportRule.supportsBank(backupId, transaction.getBank())) {
            return null;
        }

        return backupId;
    }
}