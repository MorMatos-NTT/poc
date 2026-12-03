# Module map

Must match the top-level packages in `backend`.

| Module | OpenAPI file | Publishes events | Consumes events |
| --- | --- | --- | --- |
| (example) | openapi/example.yaml | | |
| `people` | openapi/people.yaml | none | none |

## Module `people`

- Stories: US-006 (browse people, open details), US-008 (view, create or update a person).
- Entity: Person (`id`, `name`, `surname`, `dateOfBirth`, `dateOfDeath`).
- API operations: `listPeople`, `getPerson`, `createPerson`, `updatePerson` (contract version 0.1.0).
- Dependencies on other modules: none. No events are published or consumed; it needs no ADR for a module boundary.
- Authorization: roles `Registered` and `OSMDbAdmin` from the security context (ADR-0002). Test database: ADR-0001.
- Expected backend package: `people` (one top-level package; public API at the root, internals in sub-packages).
