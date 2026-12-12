package com.paynestsystem.routing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.paynestsystem.config.RoutingConfig;
import com.paynestsystem.domain.Transaction;
import com.paynestsystem.providers.PaymentProvider;
import com.paynestsystem.providers.ProviderA;
import com.paynestsystem.providers.ProviderB;
import com.paynestsystem.rules.AmountRoutingRule;
import com.paynestsystem.rules.BankSupportRule;
import com.paynestsystem.rules.FallbackRule;

class DefaultRoutingEngineTest {

    private final RoutingConfig config = new RoutingConfig();

    private final PaymentProvider randRoute = new TestProvider("RandRoute", true);

    private final PaymentProvider clearRoute = new TestProvider("ClearRoute", true);

    @Test
    void routesCorrectlyUsingActualProviders() {
        ProviderA actualRandRoute = new ProviderA(true);
        ProviderB actualClearRoute = new ProviderB(true);

        BigDecimal cutoff = providerCutoff();

        AmountRoutingRule low = new AmountRoutingRule(
                priority("randRouteAmount"),
                actualRandRoute.id(),
                null,
                cutoff);

        AmountRoutingRule high = new AmountRoutingRule(
                priority("clearRouteAmount"),
                actualClearRoute.id(),
                cutoff,
                null);

        DefaultRoutingEngine engine = createEngine(
                actualRandRoute,
                actualClearRoute,
                low,
                high);

        RouteDecision below = engine.route(
                transaction("999.99", "Capitec"));

        RouteDecision at = engine.route(
                transaction("1000.00", "Capitec"));

        assertSame(actualRandRoute, below.getSelectedProvider());
        assertFalse(below.isFallbackUsed());

        assertSame(actualClearRoute, at.getSelectedProvider());
        assertFalse(at.isFallbackUsed());

        RouteDecision fallback = engine.route(
                transaction("1000.00", "Nedbank"));

        assertSame(actualRandRoute, fallback.getSelectedProvider());
        assertTrue(fallback.isFallbackUsed());
    }

    @Test
    void routesAmountBelowCutoffToRandRoute() {
        RouteDecision decision = createEngine(clearRoute)
                .route(transaction("999.99", "Capitec"));

        assertSame(randRoute, decision.getSelectedProvider());
        assertFalse(decision.isFallbackUsed());

        assertTrue(decision.getReason()
                .contains("Selected Provider RandRoute"));

        assertTrue(decision.getAppliedRules().stream()
                .anyMatch(rule -> rule.contains("provider=RandRoute")
                        && rule.contains("matched=true")));

        assertFalse(decision.getAppliedRules().stream()
                .anyMatch(rule -> rule.startsWith("FallbackRule")));
    }

    @Test
    void routesAmountAtCutoffToClearRoute() {
        RouteDecision decision = createEngine(clearRoute)
                .route(transaction("1000.00", "Capitec"));

        assertSame(clearRoute, decision.getSelectedProvider());
        assertFalse(decision.isFallbackUsed());

        assertTrue(decision.getReason()
                .contains("Selected Provider ClearRoute"));

        assertTrue(decision.getAppliedRules().stream()
                .anyMatch(rule -> rule.contains("provider=ClearRoute")
                        && rule.contains("matched=true")));
    }

    @Test
    void fallsBackWhenClearRouteDoesNotSupportNedbank() {
        RouteDecision decision = createEngine(clearRoute)
                .route(transaction("1000.00", "Nedbank"));

        assertSame(randRoute, decision.getSelectedProvider());
        assertTrue(decision.isFallbackUsed());

        assertTrue(decision.getReason()
                .contains("Provider ClearRoute does not support Nedbank"));

        assertTrue(decision.getReason()
                .contains("Using Provider RandRoute as fallback"));

        assertTrue(decision.getAppliedRules().stream()
                .anyMatch(rule -> rule.startsWith("FallbackRule")
                        && rule.contains("primary=ClearRoute")
                        && rule.contains("backup=RandRoute")));
    }

    @Test
    void returnsNoProviderForUnsupportedBank() {
        RouteDecision decision = createEngine(clearRoute)
                .route(transaction("1000.00", "FNB"));

        assertNull(decision.getSelectedProvider());
        assertFalse(decision.isFallbackUsed());

        assertTrue(decision.getReason()
                .contains("Unsupported bank: FNB"));

        assertEquals(
                List.of("BankSupportRule [priority="
                        + priority("bankSupport")
                        + ", bank=FNB, supported=false]"),
                decision.getAppliedRules());
    }

    @Test
    void fallsBackWhenClearRouteIsUnavailable() {
        PaymentProvider unavailableClearRoute = new TestProvider(clearRoute.id(), false);

        RouteDecision decision = createEngine(unavailableClearRoute)
                .route(transaction("1000.00", "Capitec"));

        assertSame(randRoute, decision.getSelectedProvider());
        assertTrue(decision.isFallbackUsed());

        assertTrue(decision.getReason()
                .contains("Provider ClearRoute is unavailable"));

        assertTrue(decision.getReason()
                .contains("Using Provider RandRoute as fallback"));

        assertTrue(decision.getAppliedRules().stream()
                .anyMatch(rule -> rule.startsWith("FallbackRule")
                        && rule.contains("backup=RandRoute")));
    }

    @Test
    void routesAtSummitRouteCutoffWithoutOverlappingAmountRules() {
        PaymentProvider summitRoute = new TestProvider("SummitRoute", true);

        BigDecimal clearRouteMinimum = providerCutoff();
        BigDecimal summitRouteMinimum = new BigDecimal("20000.00");

        AmountRoutingRule randRouteRule = new AmountRoutingRule(
                priority("randRouteAmount"),
                randRoute.id(),
                null,
                clearRouteMinimum);

        AmountRoutingRule clearRouteRule = new AmountRoutingRule(
                priority("clearRouteAmount"),
                clearRoute.id(),
                clearRouteMinimum,
                summitRouteMinimum);

        AmountRoutingRule summitRouteRule = new AmountRoutingRule(
                3,
                summitRoute.id(),
                summitRouteMinimum,
                null);

        Map<String, Set<String>> supportedBanks = new HashMap<>(config.getSupportedBanks());

        supportedBanks.put(
                summitRoute.id(),
                Set.of("Capitec"));

        BankSupportRule bankSupportRule = new BankSupportRule(
                priority("bankSupport"),
                supportedBanks);

        Map<String, String> backupProviders = new HashMap<>(config.getBackupProviders());

        backupProviders.put(
                summitRoute.id(),
                clearRoute.id());

        FallbackRule fallbackRule = new FallbackRule(
                priority("fallback"),
                bankSupportRule,
                backupProviders);

        DefaultRoutingEngine engine = new DefaultRoutingEngine(
                List.of(
                        randRouteRule,
                        clearRouteRule,
                        summitRouteRule,
                        bankSupportRule,
                        fallbackRule),
                List.of(randRoute, clearRoute, summitRoute));

        Transaction belowCutoff = transaction("19999.99", "Capitec");

        assertFalse(summitRouteRule.matches(belowCutoff));

        RouteDecision belowDecision = engine.route(belowCutoff);

        assertSame(clearRoute, belowDecision.getSelectedProvider());
        assertFalse(belowDecision.isFallbackUsed());

        Transaction atCutoff = transaction("20000.00", "Capitec");

        assertFalse(clearRouteRule.matches(atCutoff));

        RouteDecision atDecision = engine.route(atCutoff);

        assertSame(summitRoute, atDecision.getSelectedProvider());
        assertFalse(atDecision.isFallbackUsed());
    }

    @Test
    void triesLowerPriorityNumberFirstWhenBothAmountRulesMatch() {
        BigDecimal cutoff = providerCutoff();

        AmountRoutingRule clearRouteRule = new AmountRoutingRule(
                priority("clearRouteAmount"),
                clearRoute.id(),
                cutoff,
                null);

        AmountRoutingRule randRouteRule = new AmountRoutingRule(
                priority("randRouteAmount"),
                randRoute.id(),
                cutoff,
                null);

        RouteDecision decision = createEngine(
                randRoute,
                clearRoute,
                clearRouteRule,
                randRouteRule)
                .route(transaction("1000.00", "Capitec"));

        assertSame(randRoute, decision.getSelectedProvider());
        assertFalse(decision.isFallbackUsed());

        assertTrue(decision.getReason()
                .contains("amount-rule priority "
                        + priority("randRouteAmount")));
    }

    @Test
    void usesRegistrationOrderWhenMatchingAmountRulesHaveEqualPriority() {
        BigDecimal cutoff = providerCutoff();
        int equalPriority = priority("randRouteAmount");

        AmountRoutingRule clearRouteRule = new AmountRoutingRule(
                equalPriority,
                clearRoute.id(),
                cutoff,
                null);

        AmountRoutingRule randRouteRule = new AmountRoutingRule(
                equalPriority,
                randRoute.id(),
                cutoff,
                null);

        Transaction payment = transaction("1000.00", "Capitec");

        RouteDecision clearRouteFirst = createEngine(
                randRoute,
                clearRoute,
                clearRouteRule,
                randRouteRule)
                .route(payment);

        RouteDecision randRouteFirst = createEngine(
                randRoute,
                clearRoute,
                randRouteRule,
                clearRouteRule)
                .route(payment);

        assertSame(
                clearRoute,
                clearRouteFirst.getSelectedProvider());

        assertSame(
                randRoute,
                randRouteFirst.getSelectedProvider());

        assertFalse(clearRouteFirst.isFallbackUsed());
        assertFalse(randRouteFirst.isFallbackUsed());

        assertTrue(clearRouteFirst.getReason()
                .contains("Equal priorities follow registration order."));
    }

    @Test
    void returnsNoProviderWhenPrimaryAndBackupAreUnavailable() {
        PaymentProvider unavailableRandRoute = new TestProvider(randRoute.id(), false);

        PaymentProvider unavailableClearRoute = new TestProvider(clearRoute.id(), false);

        BigDecimal cutoff = providerCutoff();

        AmountRoutingRule randRouteRule = new AmountRoutingRule(
                priority("randRouteAmount"),
                unavailableRandRoute.id(),
                null,
                cutoff);

        AmountRoutingRule clearRouteRule = new AmountRoutingRule(
                priority("clearRouteAmount"),
                unavailableClearRoute.id(),
                cutoff,
                null);

        RouteDecision decision = createEngine(
                unavailableRandRoute,
                unavailableClearRoute,
                randRouteRule,
                clearRouteRule)
                .route(transaction("1000.00", "Capitec"));

        assertNull(decision.getSelectedProvider());
        assertTrue(decision.isFallbackUsed());

        assertTrue(decision.getReason()
                .contains("Provider ClearRoute is unavailable"));

        assertTrue(decision.getReason()
                .contains("Backup Provider RandRoute is unavailable"));

        assertTrue(decision.getAppliedRules().stream()
                .anyMatch(rule -> rule.startsWith("FallbackRule")));
    }

    @Test
    void returnsNoProviderWhenNoAmountRuleMatches() {
        AmountRoutingRule randRouteRule = new AmountRoutingRule(
                priority("randRouteAmount"),
                randRoute.id(),
                null,
                providerCutoff());

        AmountRoutingRule clearRouteRule = new AmountRoutingRule(
                priority("clearRouteAmount"),
                clearRoute.id(),
                new BigDecimal("2000.00"),
                null);

        RouteDecision decision = createEngine(
                randRoute,
                clearRoute,
                randRouteRule,
                clearRouteRule)
                .route(transaction("1500.00", "Capitec"));

        assertNull(decision.getSelectedProvider());
        assertFalse(decision.isFallbackUsed());

        assertTrue(decision.getReason()
                .contains("No amount rule matched"));

        assertTrue(decision.getReason()
                .contains("Fallback was not attempted"));

        assertEquals(
                List.of(
                        "BankSupportRule [priority="
                                + priority("bankSupport")
                                + ", bank=Capitec, supported=true]",

                        "AmountRoutingRule [provider=RandRoute, priority="
                                + priority("randRouteAmount")
                                + ", matched=false]",

                        "AmountRoutingRule [provider=ClearRoute, priority="
                                + priority("clearRouteAmount")
                                + ", matched=false]"),
                decision.getAppliedRules());

        assertFalse(decision.getAppliedRules().stream()
                .anyMatch(rule -> rule.startsWith("FallbackRule")));
    }

    @Test
    void rejectsBackupWhenBankIsNotSupported() {
        PaymentProvider unavailableRandRoute = new TestProvider(randRoute.id(), false);

        BigDecimal cutoff = providerCutoff();

        AmountRoutingRule randRouteRule = new AmountRoutingRule(
                priority("randRouteAmount"),
                randRoute.id(),
                null,
                cutoff);

        AmountRoutingRule clearRouteRule = new AmountRoutingRule(
                priority("clearRouteAmount"),
                clearRoute.id(),
                cutoff,
                null);

        RouteDecision decision = createEngine(
                unavailableRandRoute,
                clearRoute,
                randRouteRule,
                clearRouteRule)
                .route(transaction("500.00", "Nedbank"));

        assertNull(decision.getSelectedProvider());
        assertTrue(decision.isFallbackUsed());

        assertTrue(decision.getReason()
                .contains("Provider RandRoute is unavailable"));

        assertTrue(decision.getReason()
                .contains("Backup Provider ClearRoute does not support Nedbank"));

        assertTrue(decision.getAppliedRules().stream()
                .anyMatch(rule -> rule.startsWith("FallbackRule")
                        && rule.contains("primary=RandRoute")
                        && rule.contains("backup=ClearRoute")));
    }

    @Test
    void returnsNoProviderWhenBackupIsNotConfigured() {
        PaymentProvider unavailableClearRoute = new TestProvider(clearRoute.id(), false);

        BankSupportRule bankSupportRule = new BankSupportRule(
                priority("bankSupport"),
                config.getSupportedBanks());

        FallbackRule fallbackRule = new FallbackRule(
                priority("fallback"),
                bankSupportRule,
                Map.of());

        AmountRoutingRule clearRouteRule = new AmountRoutingRule(
                priority("clearRouteAmount"),
                clearRoute.id(),
                providerCutoff(),
                null);

        DefaultRoutingEngine engine = new DefaultRoutingEngine(
                List.of(
                        clearRouteRule,
                        bankSupportRule,
                        fallbackRule),
                List.of(randRoute, unavailableClearRoute));

        RouteDecision decision = engine.route(
                transaction("1000.00", "Capitec"));

        assertNull(decision.getSelectedProvider());
        assertTrue(decision.isFallbackUsed());

        assertTrue(decision.getReason()
                .contains("No backup provider is configured for Provider ClearRoute"));

        assertTrue(decision.getAppliedRules().stream()
                .anyMatch(rule -> rule.startsWith("FallbackRule")
                        && rule.contains("backup=null")));
    }

    @Test
    void returnsNoProviderWhenBackupIsNotRegistered() {
        PaymentProvider unavailableClearRoute = new TestProvider(clearRoute.id(), false);

        BankSupportRule bankSupportRule = new BankSupportRule(
                priority("bankSupport"),
                config.getSupportedBanks());

        FallbackRule fallbackRule = new FallbackRule(
                priority("fallback"),
                bankSupportRule,
                config.getBackupProviders());

        AmountRoutingRule clearRouteRule = new AmountRoutingRule(
                priority("clearRouteAmount"),
                clearRoute.id(),
                providerCutoff(),
                null);

        DefaultRoutingEngine engine = new DefaultRoutingEngine(
                List.of(
                        clearRouteRule,
                        bankSupportRule,
                        fallbackRule),
                List.of(unavailableClearRoute));

        RouteDecision decision = engine.route(
                transaction("1000.00", "Capitec"));

        assertNull(decision.getSelectedProvider());
        assertTrue(decision.isFallbackUsed());

        assertTrue(decision.getReason()
                .contains("Backup Provider RandRoute is not registered"));

        assertTrue(decision.getAppliedRules().stream()
                .anyMatch(rule -> rule.startsWith("FallbackRule")
                        && rule.contains("backup=RandRoute")));
    }

    private DefaultRoutingEngine createEngine(
            PaymentProvider clearRouteProvider) {

        BigDecimal cutoff = providerCutoff();

        AmountRoutingRule randRouteRule = new AmountRoutingRule(
                priority("randRouteAmount"),
                randRoute.id(),
                null,
                cutoff);

        AmountRoutingRule clearRouteRule = new AmountRoutingRule(
                priority("clearRouteAmount"),
                clearRouteProvider.id(),
                cutoff,
                null);

        return createEngine(
                randRoute,
                clearRouteProvider,
                randRouteRule,
                clearRouteRule);
    }

    private DefaultRoutingEngine createEngine(
            PaymentProvider randRouteProvider,
            PaymentProvider clearRouteProvider,
            AmountRoutingRule firstAmountRule,
            AmountRoutingRule secondAmountRule) {

        BankSupportRule bankSupportRule = new BankSupportRule(
                priority("bankSupport"),
                config.getSupportedBanks());

        FallbackRule fallbackRule = new FallbackRule(
                priority("fallback"),
                bankSupportRule,
                config.getBackupProviders());

        return new DefaultRoutingEngine(
                List.of(
                        firstAmountRule,
                        secondAmountRule,
                        bankSupportRule,
                        fallbackRule),
                List.of(randRouteProvider, clearRouteProvider));
    }

    private int priority(String ruleName) {
        return config.getRulePriorities().get(ruleName);
    }

    private BigDecimal providerCutoff() {
        return config.getThresholds().get("providerBMinimumAmount");
    }

    private Transaction transaction(String amount, String bank) {
        return new Transaction(
                new BigDecimal(amount),
                bank,
                Instant.EPOCH);
    }

    private record TestProvider(
            String id,
            boolean available) implements PaymentProvider {

        @Override
        public boolean isAvailable() {
            return available;
        }

        @Override
        public boolean process(Transaction transaction) {
            throw new AssertionError(
                    "Routing should only select a provider");
        }
    }
}