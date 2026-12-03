---
id: US-008
screen: SCR-002-008
title: View create or update a person
status: draft_review_required
implementation_readiness: blocked
confidence: high
capabilities: [CAP-008]
business_rules: [BR-010, BR-011]
scenarios: [SC-017, SC-018, SC-019]
ambiguities: [AMB-F-003, AMB-F-006, AMB-F-012]
source_snapshot: 0d69454989c02add44fcf4dac6afab3a816ea2b6927f9ac87951fb7254de5917
created_on: '2026-09-25'
---

# US-008 - View, Create or Update a Person

## User Story

**As a** registered user, **I want to** consult a person's details, **so that** I can view their identity and dates. **As an** administrator, I also want to create or update these details to maintain the people catalogue.

Screen: **MainFlow.PersonDetails**. Route: `PersonDetails`. Capability: `CAP-007`.

This is a source-derived functional draft. Read-only versus editable controls are evidenced in the UI; the complete server write-authorization contract remains unresolved.

## Preconditions and Fields

- The screen receives `PersonId` and fetches the selected person's record. The people list also opens this screen in a creation context.
- The client gate checks registered status. Inputs are enabled and Save is visible according to a separately fetched administrator-check result.

| Field | Observed UI contract |
|---|---|
| Name | Required text; maximum 50 characters |
| Surname | Required text; maximum 50 characters |
| Date of Birth | Required date |
| Date of Death | Optional date; unknown-date representation needs approval |

## Functional Requirements

| ID | Requirement | Evidence |
|---|---|---|
| FR-01 | Display the selected person's name, surname and dates. In creation context, expose the same data-entry fields. | UI input bindings and incoming navigation |
| FR-02 | Enable editing and show Save only when the administrator-check result permits the UI controls; other registered viewers receive disabled fields. | Input-enabled and Save-visible expressions |
| FR-03 | Validate date inputs before the form-valid persistence branch. Report invalid dates on the birth-date field. | `BR-010`, `SC-014`, `SC-015` |
| FR-04 | Submit a valid person record to create-or-update; after a successful return, display "Person Updated Successfully" and open the people list. | `SC-016`, save handler |
| FR-05 | Provide Back navigation to the people list without invoking Save through that control. | Back handler |

## Acceptance Criteria

These candidates require approval of the date and permission contracts. The disputed today/sentinel cases are separately retained below as characterization observations.

| ID | Given | When | Then |
|---|---|---|---|
| AC-01 | A person is selected and its data is available | The screen renders | Name, surname, birth date and available death date are presented. |
| AC-02 | The administrator-check result is true | The form renders | Its inputs are enabled and Save is visible. |
| AC-03 | The administrator-check result is false and the registered gate passes | The form renders | Inputs are disabled and Save is not visible. |
| AC-04 | The birth date is in the future | Save validation runs | The birth-date field is invalidated with "DOB cannot be in future" and invalid form data does not enter the save branch. |
| AC-05 | Birth is after a provided death date that is not the source sentinel | Save validation runs | The birth-date field is invalidated with "DOB cannot be greater than DOD". |
| AC-06 | The form is valid and persistence succeeds | Save completes | "Person Updated Successfully" is displayed and the Person screen opens. |
| AC-07 | The details screen is open | Back is selected | The Person screen opens without this control calling Save. |

## Observed Behaviour Requiring a Decision

- `SC-014`: birth equal to today is also rejected by the source's on-or-after comparison, despite the message referring only to the future. Do not approve this boundary implicitly.
- `SC-015`: the ordering check is bypassed when death converts to `1900-01-01`. The sentinel is not an approved target domain date.
- `BR-011`: the inspected core save directly calls persistence without the client date checks. Their presence in React alone would not establish trusted validation in Java.

## Open Questions and Implementation Blockers

- **AMB-F-007:** Decide whether birth today is valid, approve missing/unknown-death semantics and define server-enforced date invariants.
- **AMB-F-005:** Approve per-operation authorization and role combinations. UI restrictions do not establish the server write contract.
- **US-008-Q1:** Confirm creation defaults, unknown/deleted identifiers, duplicate-person handling, save failures and unsaved-change navigation. No confirmation dialog or delete operation is established by these handlers.

## Evidence and Dependencies

- [Screen model](../docs/specs/ui/screens/SCR-002-008_MainFlow_PersonDetails.yaml): fields, required flags, editing conditions and navigation.
- [Date validation and save handler](../docs/outsystems-exports/MovieMania.v10/scripts/MovieMania.MainFlow.PersonDetails.mvc.js#L612): `EF-007`.
- [Core person save](../docs/outsystems-exports/OSMDb_Coremodule.v1/Actions.ActionPersonCreateOrUpdate.cs#L39): `EF-008`.
- [Business rules](../docs/specs/functional/business-rules.yaml), [source scenarios](../docs/specs/functional/behaviours.yaml) and [functional review](../docs/specs/docs/functional-review.md).
- [US-006: people catalogue](US-006-browse-people.md); people are also referenced by [US-005: cast/crew assignment](US-005-assign-cast-and-crew.md).

No original-runtime test or browser validation has been performed. Target: React and Java; date-policy and authorization decisions remain open.