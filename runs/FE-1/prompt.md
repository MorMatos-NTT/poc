Implement the approved frontend stories US-006-FE and US-008-FE (module `people`, Angular) in C:\AgentsTestePOC_Santander\poc\frontend.

Inputs
- Stories (acceptance criteria approved by the owner on 2026-12-04): C:\AgentsTestePOC_Santander\poc\contracts\functional\US-006-FE.md and US-008-FE.md
- Contract (frozen, 0.1.0): C:\AgentsTestePOC_Santander\poc\contracts\openapi\people.yaml. Generated types: package `@team/contracts` (`file:../contracts`, already generated in poc\contracts\ts by `npm run generate:ts`; regenerate only if missing). It contains types only (openapi-typescript).
- Backend stories (the API behaviour): C:\AgentsTestePOC_Santander\poc\contracts\functional\US-006.md and US-008.md. The running backend is poc\backend with Spring profile `local` on http://localhost:8089 (HTTP Basic users admin/admin123 = OSMDbAdmin, registered/registered123 = Registered). Do not modify the backend or the contracts.
- Harness: C:\AgentsTestePOC_Santander\dev-harness-main (AGENTS.md, POLICY.md, core\briefs\frontend.md, stacks\angular\skills\*, skills\ux-localisation, gates)

Rules
- Work only in poc\frontend. The project already contains the example skeleton (Angular 22, Transloco, Vitest, eslint with angular-eslint). Keep the Angular version pin; replace the example feature (`example` folder, `/examples` proxy) by the `people` feature described in the stories. Do not read or modify poc\acceptance, poc\runs or poc\backend.
- Node: Angular 22 needs Node 22. In every shell first run: `$env:PATH="$env:LOCALAPPDATA\Programs\node22;$env:PATH"` (the default Node 20 does not work for Angular 22).
- No hand-written DTOs: only type aliases of the generated types in `src/app/people/api-types.ts` (see the stories). All user-visible text through Transloco (en and pt identical keys). Tests carry the qualified tag `US-006-FE/AC-nn` or `US-008-FE/AC-nn` in the test name or a comment, so that every AC of both stories has at least one test.
- The development tooling (test-user selector sending `X-Dev-User`, and the development proxy that maps it to Basic credentials and forwards `/people` and `/people/**` to http://localhost:8089, never `/app/**`) is described in the stories; it must not exist in the production build.
- Gates (run from poc\frontend with Node 22 on PATH): `npm run lint`, `npm test -- --watch=false`, `npm run build`, then `node ..\..\dev-harness-main\gates\run.mjs --stack angular --us <story file>` for each story (includes lint, test, build, no-handwritten-dtos, i18n-parity and AC coverage). Fix until green; never skip or disable tests or rules.
- Do not commit, push or merge.

Final report (concise): files created or changed, how each AC of both stories is covered by tests, how many times you ran the gates and why each failed, gate results, assumptions you made, anything ambiguous or contradictory in the stories or contract, and how to start the app for manual testing (backend and frontend commands).
