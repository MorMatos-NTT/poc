---
id: US-006
screen: SCR-002-006
title: Browse people and open their details
status: draft_review_required
implementation_readiness: blocked
confidence: high
capabilities: [CAP-007]
business_rules: []
scenarios: [SC-016]
ambiguities: [AMB-F-011, AMB-F-003]
source_snapshot: 0d69454989c02add44fcf4dac6afab3a816ea2b6927f9ac87951fb7254de5917
created_on: '2026-09-25'
---

# US-006 - Browse People and Open Their Details

## User Story

**As a** registered user, **I want to** browse the people catalogue and open a person's details, **so that** I can consult the people represented in the application. **As an** administrator, I also want to start adding a person from this list.

Screen: **MainFlow.Person**. Route: `Person`. Capability: `CAP-006`.

This is a source-derived functional draft. Administrative control visibility does not establish write authorization in a downstream screen or API.

## Preconditions and Displayed Data

- The client screen gate checks registered status; the screen has no declared navigation inputs.
- The table is bound to the fetched people dataset. A separate data action supplies the administrator-check result.
- Each row displays name, surname and date of birth. Date of death is rendered only when it is not the platform's null date.
- The name is a link to PersonDetails carrying the selected person's identifier.
- Add Person is visible when the administrator-check result is true.

## Functional Requirements

| ID | Requirement | Evidence |
|---|---|---|
| FR-01 | Present people from the fetched dataset in a table with the recovered identity and date fields. | UI model, `SC-013` |
| FR-02 | Open PersonDetails for the person selected through a row's name link. | Row navigation binding |
| FR-03 | Expose Add Person when the administrator-check result is true and open the details form in its creation context. | `BR-019`, Add Person navigation |
| FR-04 | Do not render a null-date sentinel as an ordinary date of death in the list. | Conditional date-of-death rendering |

## Acceptance Criteria

These candidates describe the demonstrated list UI, not a complete query or access-control contract.

| ID | Given | When | Then |
|---|---|---|---|
| AC-01 | The registered-user gate passes and people data is available | The view renders | The table displays the fetched people's names, surnames and birth dates. |
| AC-02 | A displayed person has a non-null date of death | That row renders | The death date is displayed. |
| AC-03 | A displayed person has the null-date representation | That row renders | No ordinary death-date value is rendered for that field. |
| AC-04 | A person row is displayed | Its name link is selected | PersonDetails opens with that person's identifier. |
| AC-05 | The administrator-check result is true | The user selects Add Person | The control is visible and opens the person creation context. |
| AC-06 | The administrator-check result is false | The page renders | Add Person is not visible. |

## Open Questions and Implementation Blockers

- **AMB-F-005:** Complete the server permission contract and role combinations. Do not infer permission to write from a visible Add Person button or assume administrators also hold registered status.
- **US-006-Q1:** Confirm query filtering/order, complete record coverage, loading, empty-result and fetch-error behaviour. No search, pagination or delete action is established by this screen's recovered controls.
- **US-006-Q2:** Approve the target representation of an unknown death date and display format; it must align with PersonDetails.
- These questions are local story gaps, not newly approved canonical business rules.

## Evidence and Dependencies

- [Screen model](../docs/specs/ui/screens/SCR-002-006_MainFlow_Person.yaml): table, date condition, Add Person visibility and row links.
- [People view](../docs/outsystems-exports/MovieMania.v10/scripts/MovieMania.MainFlow.Person.mvc.js#L148): `EF-013`.
- [Client gate](../docs/outsystems-exports/MovieMania.v10/scripts/MovieMania.MainFlow.Person.mvc.js#L495): `EF-015`.
- [Business rules](../docs/specs/functional/business-rules.yaml): `BR-019`; [source scenarios](../docs/specs/functional/behaviours.yaml): `SC-013`.
- [Functional review](../docs/specs/docs/functional-review.md) and [screen catalogue](../docs/specs/ui/screens/catalogue.yaml): PersonDetails `SCR-002-008`.

No original-runtime test or browser validation has been performed. This screen does not replace the separate background person-bootstrap requirement.