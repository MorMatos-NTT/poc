# ADR-0001: POC backend tests use H2 in PostgreSQL mode

- Status: Accepted (decided by the POC owner on 2026-12-03)
- Reversible: yes

## Context

- Skill `stacks/java/skills/java-testing-boot4.md` requires real databases via Testcontainers and forbids H2 as a stand-in for the production DB.
- The POC machine has no Docker, and the owner may not be able to install it.
- ASSUMPTION: the production database is PostgreSQL.

## Decision

For this POC only, backend tests use H2 in PostgreSQL compatibility mode (`MODE=PostgreSQL`).
The same configuration is used in every measured run.

## Consequences

| Area | Effect |
|---|---|
| Realism | Persistence behaviour is less realistic (types, SQL dialect, constraints). |
| Code | No PostgreSQL-specific SQL; only SQL that H2 can run. |
| Baseline | If Docker becomes available, repeat the baseline with Testcontainers and compare results. |
| Skill | `java-testing-boot4.md` carries a conditional exception that references this ADR. |
| Scope | POC only; does not change the rule for the real project. |

## Reversal

Switch the test datasource to Testcontainers (PostgreSQL), remove H2 test configuration, and supersede this ADR.

## Open questions

- Is Docker installable on the POC machine later?
