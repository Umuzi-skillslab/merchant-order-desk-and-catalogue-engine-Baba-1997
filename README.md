# PayNest Merchant Order Desk and Unified Checkout

## About

I built this Java application as part of my Java capstone projects.

In Capstone 1, I created a merchant order system that allows merchants to create customers, add products to orders and calculate order totals.

In Capstone 3, I extended the application by adding Card, EFT and Wallet payments.

In Capstone 4, I added a payment routing engine that selects a payment provider based on the transaction amount, bank support and provider availability. I also added fallback functionality and transaction risk classification.

All payments are simulated.

## Technologies Used

- Java 21
- Maven
- JUnit 5
- VS Code

## Project Structure

```text
src
├── main/java/com/paynestsystem
│   ├── app
│   ├── config
│   ├── domain
│   ├── payment
│   ├── presentation
│   ├── providers
│   ├── risk
│   ├── routing
│   ├── rules
│   └── service
└── test/java/com/paynestsystem
    ├── domain
    ├── payment
    ├── risk
    └── routing
```

## Capstone 1 - Merchant Order Desk

The application allows a merchant to do the following.

- Create customers and products.
- Create orders.
- Add products to an order.
- Calculate order totals.
- Display order summaries.
- Validate customer and product information.

I used `BigDecimal` to calculate monetary values because it allows me to work with precise decimal amounts.

## Capstone 3 - Unified Checkout and Payment

I added three payment methods.

- Card Payment
- EFT Payment
- Wallet Payment

Each payment method implements the `PaymentMethod` interface.

This allows the application to use different payment methods through the same checkout process.

### Payment Validation

- The payment amount must be greater than zero and finite.
- Card numbers must contain 16 digits after removing spaces.
- The card must not be expired.
- The CVV must contain three digits.
- The wallet balance cannot be negative.
- A wallet payment is declined if there are insufficient funds.

The order total is calculated using `BigDecimal` and converted to `double` when calling the payment interface. The checkout process checks that the conversion does not change the monetary value.

## Capstone 4 - Smart Rails Selection and Transaction Risk

The purpose of this capstone is to select a suitable payment provider for each transaction and explain why that provider was selected.

Each transaction contains the following information.

- Transaction amount
- Bank name
- Transaction timestamp

I used `BigDecimal` for transaction amounts and `Instant` for timestamps.

## Routing Configuration

I created a `RoutingConfig` class to manage the routing settings in one place.

These settings include the following.

- Transaction amount thresholds
- Risk thresholds
- Supported banks
- Backup providers
- Rule priorities

This makes it easier to update the business rules without changing the routing engine.

## Payment Providers

The application uses two simulated payment providers.

| Provider   | Supported Banks     | Preferred Amount | Backup Provider |
| ---------- | ------------------- | ---------------- | --------------- |
| RandRoute  | Capitec and Nedbank | Below R1,000     | ClearRoute      |
| ClearRoute | Capitec             | R1,000 and above | RandRoute       |

For example, a Capitec transaction of R999.99 qualifies for RandRoute, while a transaction of R1,000 qualifies for ClearRoute.

The provider must also support the bank and be available.

## Routing Rules

I implemented three types of routing rules.

### AmountRoutingRule

Checks whether the transaction amount falls within the configured minimum and maximum amounts.

The minimum amount is included, while the maximum amount is excluded.

### BankSupportRule

Checks whether a payment provider supports the transaction's bank.

For example, RandRoute supports both Capitec and Nedbank, while ClearRoute only supports Capitec.

### FallbackRule

Retrieves the configured backup provider when the preferred provider cannot be selected.

## Rule Priorities

The rule priorities are stored in `RoutingConfig`.

| Rule                   | Priority |
| ---------------------- | -------: |
| RandRoute Amount Rule  |        1 |
| ClearRoute Amount Rule |        2 |
| Bank Support Rule      |       20 |
| Fallback Rule          |       30 |

The engine first checks whether the bank is supported.

It then evaluates the amount rules, starting with the lowest priority number.

If two amount rules have the same priority, the rule that was added first is evaluated first.

Fallback is checked after the engine has evaluated the matching primary providers.

## How the Routing Engine Works

1. Check whether the bank is supported.
2. Check which amount rules match the transaction.
3. Check whether the matching provider is registered.
4. Check whether the provider supports the bank.
5. Check whether the provider is available.
6. Select the first eligible provider.
7. If matching providers cannot be selected, check the configured backup provider.
8. Return the routing decision.

If multiple amount rules match, the engine selects the first eligible provider based on priority and registration order.

## Fallback Behaviour

Fallback happens when an amount rule matches but none of the matching primary providers can be selected.

For example, if a Capitec client makes a payment of R1,000 and ClearRoute is unavailable, the engine checks whether RandRoute can be used as a backup.

The `fallbackUsed` flag records whether the engine attempted to find a backup provider.

| Scenario                                   | Fallback Used |
| ------------------------------------------ | ------------- |
| Primary provider selected successfully     | false         |
| Unsupported bank                           | false         |
| No amount rule matches                     | false         |
| Backup provider selected successfully      | true          |
| Backup provider unavailable                | true          |
| Backup provider not registered             | true          |
| Backup provider does not support the bank  | true          |
| Backup lookup finds no configured provider | true          |

A fallback attempt can be unsuccessful and still return `true` because the engine attempted to find a backup.

## Unsupported Banks

If none of the registered providers supports the bank, the engine returns no selected provider and explains why the transaction could not be routed.

For example, neither RandRoute nor ClearRoute supports FNB.

The engine does not attempt fallback in this situation.

## When No Amount Rule Matches

If no amount rule matches, the engine cannot identify a preferred provider to use when looking for a backup.

The engine returns the following.

- No selected provider.
- `fallbackUsed` set to `false`.
- A reason explaining why no amount rule matched.
- A list of the rules that were evaluated.

I created a unit test with a gap between two amount rules to test this scenario.

| Provider   | Test Amount Range |
| ---------- | ----------------- |
| RandRoute  | Below R1,000      |
| ClearRoute | R2,000 and above  |

A transaction of R1,500 does not match either rule.

The expected reason is shown below.

```text
No amount rule matched. Fallback was not attempted because no preferred provider was identified.
```

This gap was created for testing purposes only.

## Risk Classification

I used the transaction amount to determine the risk level.

The risk thresholds are stored in `RoutingConfig`.

| Transaction Amount      | Risk Level |
| ----------------------- | ---------- |
| Below R5,000            | LOW        |
| R5,000 to below R10,000 | MEDIUM     |
| R10,000 and above       | HIGH       |

### Risk Boundary Examples

| Amount     | Risk Level |
| ---------- | ---------- |
| R4,999.99  | LOW        |
| R5,000.00  | MEDIUM     |
| R9,999.99  | MEDIUM     |
| R10,000.00 | HIGH       |

## Decision Logging

I used `RouteDecision` and `DecisionLogger` to record and display the routing decisions.

Each routing decision includes the following information.

- Selected provider
- Reason for the decision
- Rules that were evaluated
- Whether fallback was attempted

The engine records each amount rule as it is evaluated, including whether the rule matched.

It also records why a provider was rejected.

This makes it easier to understand how the engine reached its decision.

## Routing Demonstration

I created four scenarios in `RoutingDemo` to demonstrate how the routing engine works.

I made ClearRoute unavailable to simulate a provider outage.

| Scenario                       |  Amount | Selected Provider | Risk | Fallback Used |
| ------------------------------ | ------: | ----------------- | ---- | ------------- |
| Low amount from Capitec        | R999.99 | RandRoute         | LOW  | false         |
| Unsupported bank (FNB)         |  R1,000 | None              | LOW  | false         |
| ClearRoute outage              |  R1,000 | RandRoute         | LOW  | true          |
| High-risk payment from Nedbank | R10,000 | RandRoute         | HIGH | true          |

### Example 1 - Unsupported Bank

A client makes a payment of R1,000 using FNB.

Neither provider supports FNB, so the engine returns no provider.

```text
Risk level: LOW

Selected provider: None

Reason: Unsupported bank: FNB

Applied rules:
BankSupportRule [priority=20, bank=FNB, supported=false]

Fallback used: false
```

### Example 2 - ClearRoute Outage

A Capitec client makes a payment of R1,000.

The amount qualifies for ClearRoute, but ClearRoute is unavailable. The engine selects RandRoute as the backup provider.

```text
Risk level: LOW

Selected provider: RandRoute

Reason:
Provider ClearRoute is unavailable.
Using Provider RandRoute as fallback.

Applied rules:
BankSupportRule [priority=20, bank=Capitec, supported=true]
AmountRoutingRule [provider=RandRoute, priority=1, matched=false]
AmountRoutingRule [provider=ClearRoute, priority=2, matched=true]
FallbackRule [priority=30, primary=ClearRoute, backup=RandRoute]

Fallback used: true
```

## How to Run the Project

Make sure Java 21 and Maven are installed.

Open the terminal in the project folder containing the `pom.xml` file.

### Compile the Project

```powershell
mvn clean compile
```

### Run the Checkout Demo

```powershell
mvn clean compile exec:java "-Dexec.mainClass=com.paynestsystem.app.PayNestApplication"
```

The checkout demo displays the order summary and processes a wallet payment of R12,700 from a starting balance of R13,000.

### Run the Routing Demo

```powershell
mvn compile
java -cp target/classes com.paynestsystem.routing.RoutingDemo
```

## Testing

I used JUnit 5 to test the application.

### Run All Tests

```powershell
mvn clean test
```

### Run Routing Tests Only

```powershell
mvn test "-Dtest=DefaultRoutingEngineTest"
```

### Run Risk Tests Only

```powershell
mvn test "-Dtest=BasicRiskEvaluatorTest"
```

### What I Tested

I tested the following scenarios.

- Customer and product validation.
- Order calculations.
- Successful and unsuccessful payments.
- Insufficient wallet funds.
- Transaction amount boundaries.
- Risk classification boundaries.
- Unsupported banks.
- Unavailable providers.
- Backup provider selection.
- Missing backup configurations.
- Unregistered backup providers.
- Rule priorities.
- Rules with equal priorities.
- Transactions where no amount rule matches.
- Routing using the actual RandRoute and ClearRoute provider classes.

I also tested a third provider called SummitRoute to check how the engine handles an additional amount range at R20,000.

For the test where no amount rule matches, I checked the selected provider, fallback flag, decision reason and applied rules together.

### Test Results

I ran `mvn clean test` on 12 December 2026. All 66 tests passed.

I also tested invalid transaction amounts, missing timestamps, empty bank names and incorrectly configured risk thresholds.

| Test Class               | Tests Passed |
| ------------------------ | -----------: |
| CustomerTest             |            7 |
| OrderItemTest            |            5 |
| OrderTest                |            7 |
| ProductTest              |            8 |
| TransactionTest          |            9 |
| PaymentMethodTest        |           10 |
| BasicRiskEvaluatorTest   |            6 |
| DefaultRoutingEngineTest |           14 |
| **Total**                |       **66** |

```text
Tests run: 66, Failures: 0, Errors: 0, Skipped: 0

BUILD SUCCESS
```

## Student

Chuma Baba Gqodi
