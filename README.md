# POSTLAIN Finance

Shared finance management for couples and households.

## Product goal
One clear household money view without erasing personal financial privacy.

## Core money spaces
- Shared: household income and expenses.
- Personal: private money for each partner.
- Goals: emergency fund, travel, vehicle, home and other targets.
- Debts: liabilities and repayment tracking.

## Principles
1. Shared finances are transparent to household members.
2. Personal finances stay private unless explicitly shared.
3. Contributions support 50/50, income-weighted, fixed, or custom rules.
4. Imported transactions retain provenance and can be corrected.
5. No banking or wallet password, PIN, or OTP is stored.
6. MoMo and bank integrations are adapters, not hard dependencies.
7. Offline-first ledger with secure synchronization when backend is enabled.

## Android direction
Kotlin, Jetpack Compose, local ledger persistence, clean domain boundaries, household-aware authorization, VND first-class with multi-currency-capable data model.

## Product domains
Identity & Household; Accounts & Wallets; Transactions; Shared/Personal allocation; Budgets; Goals; Recurring expenses; Debts; Insights; Import/Integration; Privacy & Security.

## Repository policy
main is the product source of truth. Secrets, credentials, OTPs, access tokens and real financial exports must never be committed.
