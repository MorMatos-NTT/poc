# ADR-0002: POC `people` slice uses simulated roles, no login

- Status: Accepted (decided by the POC owner on 2026-12-03)
- Reversible: yes

## Context

- `POLICY.md` requires BFF OAuth2 with a server-side session cookie when authentication is needed.
- No identity provider exists, and the source identity contract is unknown (specs AMB-F-001, AMB-F-003).

## Decision

For the POC slice `people`, authorization is enforced in the backend on the roles `Registered` and `OSMDbAdmin`, taken from the Spring Security context.
Tests use simulated users (for example `@WithMockUser`).
The login flow, BFF and OIDC are out of scope.

| Operation | Allowed roles |
|---|---|
| Read people | `Registered` or `OSMDbAdmin` |
| Create / update person | `OSMDbAdmin` only |

Rules:
- No implicit role inheritance: `OSMDbAdmin` is listed explicitly wherever it is allowed.
- `401` without a session; `403` with a session but without the required role.

## Consequences

- The login flow is untested.
- Real role names and their relationships must be confirmed before production.
- The `POLICY.md` BFF rule still applies to the real project.
- OpenAPI still declares the cookie `apiKey` security scheme.

## Reversal

Add the BFF and OIDC login; the role checks in the backend stay unchanged. Supersede this ADR.

## Open questions

- ASSUMPTION: role names `Registered` and `OSMDbAdmin` match the real identity contract. To be confirmed.
