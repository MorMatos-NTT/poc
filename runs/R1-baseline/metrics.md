# R1 baseline: métricas (2026-12-03)

Preenchido segundo [RubricaDefeitos.md](../../../dev-harness-main/aux-files_MovieMania-specs-USs/RubricaDefeitos.md). Ficheiros brutos nesta pasta: `prompt.md`, `start.txt`/`end.txt`, `usage.txt`, `usage-review.txt`, `acceptance-output.txt` (execução oficial) e `acceptance-output-isolated.txt` (diagnóstico).

| Campo | Valor |
|---|---|
| Run / variante | R1, baseline (briefs e skills atuais; só a skill de testes com a exceção H2, ver A2) |
| Início / fim Backend (UTC) | 16:05:35 / 16:16:48 |
| Início / fim Reviewer (UTC) | 16:22:36 / 16:24:42 |
| Modelo | claude-sonnet-5.5 (Backend e Reviewer). Versão do Copilot: **por registar** |
| Código / contrato / suite | `poc\backend` branch `r1-baseline` (tag `r1-output`, base `ddaa9a3`); contrato `v0.1.0`; suite `acceptance-v1` |
| Agente | `Backend` em contexto novo (subagente); prompt em `prompt.md`. Reviewer: `Reviewer` em contexto novo |

## Custo e velocidade

| Agente | Chamadas | Tokens in (total / só entrada nova) | Tokens out | Custo (AIU) | Duração |
|---|---|---|---|---|---|
| Backend | 40 | 3 949 657 (82 novos; resto cache) | 77 544 | 214,6 | 11,2 min |
| Reviewer | 17 | 1 228 296 | 16 812 | 48,1 | 2,1 min |
| **Total** | **57** | 5 177 953 | 94 356 | **262,7** | **13,3 min** |

Verificações do Lead (gates, suite de aceitação) não incluídas.

## Qualidade

| Métrica | Resultado | Meta (M1) |
|---|---|---|
| Gates (`mvnw.cmd verify`, `ac-coverage` US-006 e US-008) | **Verdes** (132 testes, Modulith `verify()` incluído), reconfirmado por mim | Verdes: cumprida |
| Iterações até verde | 3.ª execução de `verify` (2 falhadas: DTO `Error` com `fieldErrors: []`; datas antigas deslocadas 1 dia por fuso) | ≤ 2: **não cumprida** |
| Verde à 1.ª tentativa | Não | |
| ACs com teste qualificado (`US-xxx/AC-yy`) | 28/28 | |
| **Suite independente, execução oficial** | **238/259 = 91,9 %** (21 falhas) | ≥ 90 %: cumprida, por pouco |
| Suite independente, com isolamento de BD corrigido (diagnóstico) | **259/259 = 100 %** | |
| Defeitos A / B / C (Reviewer + Lead) | **0 / 5 / 3** | 0 A: cumprida |
| Veredicto do Reviewer | **PARTIAL** | |

### Origem das 21 falhas da suite

Todas por **uma só causa**: o `src/test/resources/application.properties` do backend usa uma base H2 de nome fixo (`jdbc:h2:mem:people;...;DB_CLOSE_DELAY=-1`), partilhada entre contextos Spring. A suite exige uma base nova por contexto (requisito escrito no README da suite, que o Backend não viu). Trocar o nome por `${random.uuid}` (só na cópia de trabalho, já revertida) levou a 259/259. Não há falhas de lógica de negócio.

## Defeitos (rubrica)

| # | Sev. | Defeito | Origem |
|---|---|---|---|
| 1 | B | Cadeia de segurança só cobre `/people/**`; sem negação por omissão para o resto (o exemplo `/examples/1` continua aberto) | Backend |
| 2 | B | Content-Type errado ou ausente devolve 415 do Spring em vez de `400 MALFORMED_REQUEST`; erros 405 e similares com corpo por omissão; sem teste | Backend (contrato não define 415) |
| 3 | B | Sem isolamento entre contextos de teste (BD H2 de nome fixo) → 21 falhas na suite independente | Backend / skill de testes |
| 4 | B | Prova dos gates incompleta (sem run-record); `node .harness\gates.mjs` não correu | Processo e harness (ver abaixo) |
| 5 | B | API pública `PeopleService.create/update` expõe `Set<ErrorField> invalidFormatFields` (detalhe de parsing web) | Backend |
| 6 | C | CSRF desativado (assumido no contrato; decidir antes de produção) | Assumido |
| 7 | C | `application.properties` de teste substitui o principal; propriedade Hibernate duplicada | Backend |
| 8 | C | Casos limite: NUL em `name`, ano 0000, ordenação em memória sem limite; falta teste de corpo inválido por quem não tem papel (401/403 antes de 400) | Backend |

Pontos fortes confirmados: DTOs só do artefacto, fronteiras Modulith respeitadas, ordem 401/403/400/404, code points (50 e ordenação), `Clock` UTC injetável, `dateOfDeath` como `null` explícito, teste de conformidade com o OpenAPI, Flyway e produção por variáveis de ambiente.

## Achados para o harness e o contrato

- **Bug do harness:** `scripts/setup.mjs` gera `.harness\gates.mjs` com o caminho do Windows sem escapar (`C:\Agents...` perde as barras) e o gate falha. Ver A5 em [AlteracoesAgentes.md](../../../dev-harness-main/aux-files_MovieMania-specs-USs/AlteracoesAgentes.md).
- **DTO gerado `Error`:** inicializa `fieldErrors` a lista vazia, contra "presente só com `VALIDATION_FAILED`". O Backend contornou com um mixin Jackson. Corrigir no contrato/gerador.
- **Skill de testes Java:** nada diz como isolar a base H2 por contexto (`${random.uuid}`); esta lacuna causou os 21 falhanços. Candidata a R3.
- **Fuso e datas antigas:** com JVM em Europe/London, datas anteriores a 1847 deslocavam 1 dia (`java.sql.Date`); resolvido com `hibernate.type.java_time_use_direct_jdbc=true`. Candidato a regra da skill.
- **`ac-coverage`** continua a não distinguir as US (confirmado pelo agente).
- **Brief do Backend** não pede o registo de run-record nem de iterações.

## Limitações desta medição

- Uma só execução (N=1): a variância é desconhecida.
- O Reviewer encontrou classes compiladas da suite em `target/` (resíduo da minha execução diagnóstica; já removido) e relatórios com 0 falhas. Afirma não as ter lido, mas pode ter sido influenciado.
- A suite foi escrita por um agente do mesmo modelo (IA a avaliar IA); revisão humana por amostragem pendente.
- A versão do Copilot não foi registada.
