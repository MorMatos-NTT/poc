import { spawnSync } from 'node:child_process';
const r = spawnSync('node', ["C:\\AgentsTestePOC_Santander\\dev-harness-main/gates/run.mjs", '--stack', "java"], { stdio: 'inherit' });
process.exit(r.status ?? 1);
