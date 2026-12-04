Implement the approved user stories US-006 and US-008 (module `people`) in the backend repo C:\AgentsTestePOC_Santander\poc\backend.

Inputs
- Stories: C:\AgentsTestePOC_Santander\poc\contracts\functional\US-006.md and US-008.md
- Contract: C:\AgentsTestePOC_Santander\poc\contracts\openapi\people.yaml, pinned at version 0.1.0 (git tag contracts/v0.1.0). DTOs are already published as com.example.contracts:poc-contracts-dto:0.1.0 in ~/.m2 (the backend pom already depends on it).
- Accepted ADRs: C:\AgentsTestePOC_Santander\poc\contracts\architecture\adr (0001 H2 in PostgreSQL mode for tests, 0002 simulated roles, no login)
- Harness: C:\AgentsTestePOC_Santander\dev-harness-main (AGENTS.md, POLICY.md, core\briefs\backend.md, stacks\java\skills)

Rules
- Work only in poc\backend. Do not modify poc\contracts. Do not read or modify C:\AgentsTestePOC_Santander\poc\acceptance or poc\runs.
- Windows: use `.\mvnw.cmd`. Gate: `.\mvnw.cmd -B verify`, then `node .harness\gates.mjs`, and for AC traceability `node C:\AgentsTestePOC_Santander\dev-harness-main\gates\run.mjs --stack java --us <path to each US file>`.
- Do not commit, push or merge.
- Backend only; no frontend, no login flow.

Final report (concise): files created or changed, how each AC of both stories is covered by tests, number of times you ran `.\mvnw.cmd verify` (iterations) and why each failed, gate results, assumptions you made, and anything in the contract or stories you found ambiguous or contradictory.
