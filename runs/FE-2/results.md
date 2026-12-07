# FE-2: ronda de correções do frontend (2026-12-07)

Correção dos defeitos do FE-1. Ponto de partida: tag `fe-1-output`. Resultado: tag `fe-2-output`. Prompt: `prompt.md`. Agente `Frontend` em contexto novo, com o resultado do Reviewer como entrada. Pin do Angular e anotações do CLI tratados pelo Lead antes (commit `db452ac`).

| Defeito | Correção | Verificação |
|---|---|---|
| F1 (A) mensagem de sucesso reaparece em reload ou Voltar | só se aceita `saved` de navegações iniciadas pela app (`trigger imperative` e sem `replaceUrl`), e removida do histórico depois de mostrada (`Location.replaceState`) | testes com `initialNavigation` e `historyGo` reais; **confirmado em browser (Chromium)**: depois de guardar o estado do histórico não tem `saved`; recarregar, Voltar e Avançar não mostram mensagem |
| F2 (A) versão do Angular não fixa | pins exatos em `package.json`/lockfile, `.npmrc save-exact`; gate novo `angular-pin`; corrigido também `examples/frontend` | `npm ci` e gate `angular-pin` PASS |
| F3 (B) data parcial apagada no `type="date"` | `[value]` ligado a um sinal `initial` (só carga e reposição), sem escrita a partir do evento `input` | teste com spy no setter; **confirmado em browser**: escrever mês e dia deixa `badInput: true` e o valor mantém-se; completar o ano dá `1990-05-15` |
| F4 (B) "em branco" JS vs Java | `isBlank` com o conjunto exato de `Character.isWhitespace` | testes: U+00A0, U+2007, U+202F, U+FEFF não são brancos; U+001F, U+3000, U+1680, U+2028, U+000B são |
| F5 (B) pedidos sem cancelamento; fuso AC-04 | `switchMap` e `takeUntilDestroyed`; teste de AC-04 com `process.env.TZ` em 3 fusos, com asserção de que o fuso mudou | testes de mudança de `:id` e de saída durante o guardar |
| F6 (C) foco, `aria-required`, rota curinga, `track`, alvos de 44 px | feito | foco após "Try again" confirmado em browser (passa para o `h1`) |

## Resultados

- Testes: **147** verdes (eram 116). Gates `lint`, `test`, `build`, `no-handwritten-dtos`, `i18n-parity`, `angular-pin` e `ac-coverage` (agora com id da US) PASS nas duas US, reconfirmados pelo Lead.
- As novas verificações dos testes foram validadas pelo agente revertendo cada correção (os testes falharam), e F1, F3 e o foco foram confirmados por mim num browser real contra o backend.
- Não verificado: aspeto visual dos alvos de 44 px; pt no browser.
- Efeito colateral aceite: sair da página durante um guardar aborta o pedido no cliente; o servidor pode já o ter processado.
- Reviewer: ainda não voltou a rever esta ronda.

## Revis�o (Reviewer, contexto novo)

**PASS**: F1, F3, F4, F5, F6 e F2 confirmados como corrigidos, com testes que afirmam o comportamento (o teste de fuso n�o � vazio). 5 observa��es menores: foco em falha de carga sem verificar onde est� o foco; sair a meio de um guardar aborta o pedido no cliente (o servidor pode j� o ter processado); testes dependem de internos do Angular (?routerPageId, initialNavigation); o teste de fuso exige runner por processo; a rota curinga s� cobre /app/**. O Reviewer n�o teve shell, por isso n�o correu gates nem diff.

## Descida para Angular 21 (2026-12-07)

Para alinhar com o POLICY.md do harness original (Angular 21), `poc\frontend` passou a usar o conjunto de depend�ncias do `examples/frontend` integrado: `@angular/*` 21.2.27 (`build` e `cli` 21.2.31), TypeScript ~5.9.3, Vitest ^4.0.8, angular-eslint 21.4.0, lockfile do exemplo. Sem altera��es ao c�digo da aplica��o.

- `npm ci`, `lint` e `build` OK; **147/147 testes OK**; gates das duas US: PASS em `lint`, `test`, `build`, `no-handwritten-dtos`, `i18n-parity`, `angular-pin`, `frontend-business-rules`, `ac-coverage`. Continua a falhar `socket-pattern` (outro assunto).
- **Node:** o Angular 21 serve com o Node 20, mas o `jsdom` 31 dos testes exige Node 22.14+ (com Node 20 o Vitest n�o arranca: erro da `undici`). Os testes continuam a precisar do Node 22.
- **Browser (Chromium, contra o backend):** a mensagem de sucesso n�o reaparece em reload, Voltar nem Avan�ar (F1 confirmado); data parcial mantida (F3); datas `Jun 23, 1912` (en) e `23/06/1912` (pt); URL desconhecida redireciona para `/app/people`.
