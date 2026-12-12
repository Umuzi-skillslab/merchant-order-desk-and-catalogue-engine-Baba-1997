package com.paynestsystem.config;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class RoutingConfig {

    private Map<String, BigDecimal> thresholds;
    private final Map<String, Set<String>> supportedBanks;
    private final Map<String, String> backupProviders;
    private final Map<String, Integer> rulePriorities;

    public RoutingConfig() {

        this.thresholds = new HashMap<>();
        this.thresholds.put("providerBMinimumAmount", new BigDecimal("1000.00"));
        this.thresholds.put("mediumRiskMinimumAmount", new BigDecimal("5000.00"));
        this.thresholds.put("highRiskMinimumAmount", new BigDecimal("10000.00"));

        this.supportedBanks = Map.of(
                "RandRoute", Set.of("Capitec", "Nedbank"),
                "ClearRoute", Set.of("Capitec"));

        this.backupProviders = Map.of(
                "RandRoute", "ClearRoute",
                "ClearRoute", "RandRoute");

        this.rulePriorities = Map.of(
                "randRouteAmount", 1,
                "clearRouteAmount", 2,
                "bankSupport", 20,
                "fallback", 30);
    }

    public Map<String, BigDecimal> getThresholds() {
        return thresholds;
    }

    public void setThresholds(Map<String, BigDecimal> thresholds) {
        this.thresholds = thresholds != null
                ? new HashMap<>(thresholds)
                : new HashMap<>();
    }

    public Map<String, Set<String>> getSupportedBanks() {
        return supportedBanks;
    }

    public Map<String, String> getBackupProviders() {
        return backupProviders;
    }

    public Map<String, Integer> getRulePriorities() {
        return rulePriorities;
    }
}