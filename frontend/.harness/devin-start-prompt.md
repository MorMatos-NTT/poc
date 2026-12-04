Read C:\AgentsTestePOC_Santander\dev-harness-main/POLICY.md and C:\AgentsTestePOC_Santander\dev-harness-main/core/briefs/lead.md, then C:\AgentsTestePOC_Santander\dev-harness-main/core/briefs/frontend.md.
Work on <US-id> in this repo only. Run readiness first; stop on no-go.
Ask the driver for the next step: node C:\AgentsTestePOC_Santander\dev-harness-main/scripts/next.mjs <US-id> --contracts <contracts-path>
Pin to the contract version stated in the US.
Run `node .harness/gates.mjs` before reporting. Do not commit, push or merge.
Write the run-record to .harness/runs/<US-id>.json and a Jira update text (level 1).
