package com.paynestsystem.routing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.paynestsystem.domain.Transaction;
import com.paynestsystem.providers.PaymentProvider;
import com.paynestsystem.rules.AmountRoutingRule;
import com.paynestsystem.rules.BankSupportRule;
import com.paynestsystem.rules.FallbackRule;
import com.paynestsystem.rules.RoutingRule;

public class DefaultRoutingEngine implements RoutingEngine {

    private final List<RoutingRule> rules;
    private final List<PaymentProvider> providers;

    public DefaultRoutingEngine(
            List<RoutingRule> rules,
            List<PaymentProvider> providers) {

        this.rules = new ArrayList<>(rules);
        this.rules.sort(Comparator.comparingInt(RoutingRule::priority));
        this.providers = new ArrayList<>(providers);
    }

    @Override
    public RouteDecision route(Transaction transaction) {

        List<String> appliedRules = new ArrayList<>();
        List<String> rejectedProviders = new ArrayList<>();

        BankSupportRule bankSupportRule = findBankSupportRule();

        String bank = transaction.getBank();

        boolean bankSupported = providers.stream()
                .anyMatch(provider -> bankSupportRule.supportsBank(provider.id(), bank));

        appliedRules.add(
                "BankSupportRule [priority=" + bankSupportRule.priority()
                        + ", bank=" + bank
                        + ", supported=" + bankSupported + "]");

        if (!bankSupported) {
            return new RouteDecision(
                    null,
                    "Unsupported bank: " + bank,
                    List.copyOf(appliedRules),
                    false);
        }

        String firstPreferredId = null;

        for (RoutingRule rule : rules) {

            if (!(rule instanceof AmountRoutingRule amountRule)) {
                continue;
            }

            String providerId = amountRule.providerId();
            boolean matched = amountRule.matches(transaction);

            appliedRules.add(
                    "AmountRoutingRule [provider=" + providerId
                            + ", priority=" + amountRule.priority()
                            + ", matched=" + matched + "]");

            if (!matched) {
                continue;
            }

            if (firstPreferredId == null) {
                firstPreferredId = providerId;
            }

            PaymentProvider provider = findProvider(providerId);

            if (provider == null) {
                rejectedProviders.add(
                        "Provider " + providerId + " is not registered");

            } else if (!bankSupportRule.supportsBank(providerId, bank)) {
                rejectedProviders.add(
                        "Provider " + providerId + " does not support " + bank);

            } else if (!provider.isAvailable()) {
                rejectedProviders.add(
                        "Provider " + providerId + " is unavailable");

            } else {
                return createSuccessfulDecision(
                        provider,
                        bank,
                        amountRule,
                        rejectedProviders,
                        appliedRules);
            }
        }

        if (firstPreferredId == null) {
            return new RouteDecision(
                    null,
                    "No amount rule matched. Fallback was not attempted "
                            + "because no preferred provider was identified.",
                    List.copyOf(appliedRules),
                    false);
        }

        return evaluateFallback(
                firstPreferredId,
                bank,
                bankSupportRule,
                rejectedProviders,
                appliedRules);
    }

    private BankSupportRule findBankSupportRule() {
        return rules.stream()
                .filter(BankSupportRule.class::isInstance)
                .map(BankSupportRule.class::cast)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Bank support rule is missing"));
    }

    private FallbackRule findFallbackRule() {
        return rules.stream()
                .filter(FallbackRule.class::isInstance)
                .map(FallbackRule.class::cast)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Fallback rule is missing"));
    }

    private RouteDecision createSuccessfulDecision(
            PaymentProvider provider,
            String bank,
            AmountRoutingRule amountRule,
            List<String> rejectedProviders,
            List<String> appliedRules) {

        String reason = "Selected Provider " + provider.id()
                + " as the first eligible match for " + bank
                + " (amount-rule priority " + amountRule.priority() + "). "
                + "Lower priority numbers are tried first. "
                + "Equal priorities follow registration order.";

        if (!rejectedProviders.isEmpty()) {
            reason = String.join(". ", rejectedProviders)
                    + ". " + reason;
        }

        return new RouteDecision(
                provider,
                reason,
                List.copyOf(appliedRules),
                false);
    }

    private RouteDecision evaluateFallback(
            String firstPreferredId,
            String bank,
            BankSupportRule bankSupportRule,
            List<String> rejectedProviders,
            List<String> appliedRules) {

        FallbackRule fallbackRule = findFallbackRule();

        String fallbackReason = String.join(". ", rejectedProviders);

        String backupId = fallbackRule.configuredBackupProviderId(
                firstPreferredId);

        appliedRules.add(
                "FallbackRule [priority=" + fallbackRule.priority()
                        + ", primary=" + firstPreferredId
                        + ", backup=" + backupId + "]");

        if (backupId == null) {
            return new RouteDecision(
                    null,
                    fallbackReason
                            + ". No backup provider is configured for Provider "
                            + firstPreferredId + ".",
                    List.copyOf(appliedRules),
                    true);
        }

        PaymentProvider backup = findProvider(backupId);

        if (backup == null) {
            return new RouteDecision(
                    null,
                    fallbackReason + ". Backup Provider "
                            + backupId + " is not registered.",
                    List.copyOf(appliedRules),
                    true);
        }

        if (!bankSupportRule.supportsBank(backupId, bank)) {
            return new RouteDecision(
                    null,
                    fallbackReason + ". Backup Provider "
                            + backupId + " does not support " + bank + ".",
                    List.copyOf(appliedRules),
                    true);
        }

        if (!backup.isAvailable()) {
            return new RouteDecision(
                    null,
                    fallbackReason + ". Backup Provider "
                            + backupId + " is unavailable.",
                    List.copyOf(appliedRules),
                    true);
        }

        return new RouteDecision(
                backup,
                fallbackReason + ". Using Provider "
                        + backupId + " as fallback.",
                List.copyOf(appliedRules),
                true);
    }

    private PaymentProvider findProvider(String providerId) {
        for (PaymentProvider provider : providers) {
            if (providerId.equals(provider.id())) {
                return provider;
            }
        }

        return null;
    }
}