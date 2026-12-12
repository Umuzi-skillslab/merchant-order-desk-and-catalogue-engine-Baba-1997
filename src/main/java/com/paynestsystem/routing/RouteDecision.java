package com.paynestsystem.routing;

import java.util.List;

import com.paynestsystem.providers.PaymentProvider;

public class RouteDecision {

    private final PaymentProvider selectedProvider;
    private final String reason;
    private final List<String> appliedRules;
    private final boolean fallbackUsed;

    public RouteDecision(
            PaymentProvider selectedProvider,
            String reason,
            List<String> appliedRules,
            boolean fallbackUsed) {

        this.selectedProvider = selectedProvider;
        this.reason = reason;
        this.appliedRules = appliedRules != null
                ? List.copyOf(appliedRules)
                : List.of();
        this.fallbackUsed = fallbackUsed;
    }

    public PaymentProvider getSelectedProvider() {
        return selectedProvider;
    }

    public String getReason() {
        return reason;
    }

    public List<String> getAppliedRules() {
        return appliedRules;
    }

    public boolean isFallbackUsed() {
        return fallbackUsed;
    }

    @Override
    public String toString() {
        String providerId = selectedProvider == null
                ? "None"
                : selectedProvider.id();

        return "Selected provider: " + providerId
                + " | Reason: " + reason
                + " | Applied rules: " + appliedRules
                + " | Fallback used: " + fallbackUsed;
    }
}