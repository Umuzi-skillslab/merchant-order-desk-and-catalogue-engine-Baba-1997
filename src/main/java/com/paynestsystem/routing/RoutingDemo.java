package com.paynestsystem.routing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.paynestsystem.config.RoutingConfig;
import com.paynestsystem.domain.Transaction;
import com.paynestsystem.providers.ProviderA;
import com.paynestsystem.providers.ProviderB;
import com.paynestsystem.risk.BasicRiskEvaluator;
import com.paynestsystem.rules.AmountRoutingRule;
import com.paynestsystem.rules.BankSupportRule;
import com.paynestsystem.rules.FallbackRule;

public class RoutingDemo {

        public static void main(String[] args) {
                RoutingConfig config = new RoutingConfig();
                BigDecimal cutoff = config.getThresholds().get("providerBMinimumAmount");

                ProviderA randRoute = new ProviderA();
                ProviderB clearRoute = new ProviderB(false);

                AmountRoutingRule randRouteRule = new AmountRoutingRule(
                                config.getRulePriorities().get("randRouteAmount"),
                                randRoute.id(),
                                null,
                                cutoff);

                AmountRoutingRule clearRouteRule = new AmountRoutingRule(
                                config.getRulePriorities().get("clearRouteAmount"),
                                clearRoute.id(),
                                cutoff,
                                null);

                BankSupportRule bankSupportRule = new BankSupportRule(
                                config.getRulePriorities().get("bankSupport"),
                                config.getSupportedBanks());

                FallbackRule fallbackRule = new FallbackRule(
                                config.getRulePriorities().get("fallback"),
                                bankSupportRule,
                                config.getBackupProviders());

                DefaultRoutingEngine engine = new DefaultRoutingEngine(
                                List.of(randRouteRule, clearRouteRule, bankSupportRule, fallbackRule),
                                List.of(randRoute, clearRoute));

                BasicRiskEvaluator riskEvaluator = new BasicRiskEvaluator(config);

                printDecision(
                                "Low amount from Capitec",
                                new Transaction(new BigDecimal("999.99"), "Capitec", Instant.now()),
                                engine,
                                riskEvaluator);

                printDecision(
                                "Unsupported bank (FNB)",
                                new Transaction(new BigDecimal("1000.00"), "FNB", Instant.now()),
                                engine,
                                riskEvaluator);

                printDecision(
                                "ClearRoute outage",
                                new Transaction(new BigDecimal("1000.00"), "Capitec", Instant.now()),
                                engine,
                                riskEvaluator);

                printDecision(
                                "High-risk payment from Nedbank",
                                new Transaction(new BigDecimal("10000.00"), "Nedbank", Instant.now()),
                                engine,
                                riskEvaluator);
        }

        private static void printDecision(
                        String scenario,
                        Transaction transaction,
                        RoutingEngine engine,
                        BasicRiskEvaluator riskEvaluator) {

                System.out.println("\n" + scenario);
                System.out.println("Risk level: " + riskEvaluator.evaluate(transaction));
                new DecisionLogger().log(engine.route(transaction));
        }
}