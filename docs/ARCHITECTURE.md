# Architecture

## Domain model
A Household contains Members. A member owns personal accounts and may participate in shared accounts.

A Transaction belongs to an account and is classified as SHARED, PERSONAL, GOAL, or DEBT. Transactions may be split across scopes and categories. Imported transactions keep source metadata separately from normalized ledger data.

## Contribution strategies
Support equal split, proportional-to-income, fixed contribution, and custom percentage/amount. Rules are versioned so historical reports do not mutate when a couple changes its rule.

## Integration boundary
External providers, including MoMo, sit behind import/sync adapters. The core ledger never assumes a provider exposes a consumer transaction API. Use official authorized APIs or user-authorized import paths only. Credentials, PINs and OTPs are never collected by the ledger.

## Privacy
Shared and personal data use distinct authorization scopes. Household membership does not automatically grant access to another member's personal ledger.

## Offline-first
Local state drives immediate UX. Synchronization uses stable IDs, idempotent imports and conflict-aware writes.
