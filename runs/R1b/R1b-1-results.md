# R1b-1: resultados (2026-12-04)

Repetição 1 de 3 da baseline. Ponto de partida: tag `base-r1b`. Resultado do agente: tag `r1b-1-output` (commit `951417e`). Prompt: `prompt.md`. Sem medição de tokens e tempo (decisão de 2026-12-04).

| Campo | Valor |
|---|---|
| Agente | `Backend` em contexto novo; revisão com `Reviewer` em contexto novo |
| Contrato / suite | `v0.1.0` / `acceptance-v1` |
| Ficheiros | 19 em `src/main`, 13 em `src/test` |

## Resultados

| Verificação | R1b-1 | R1 (para comparar) |
|---|---|---|
| Testes do agente (`mvnw verify`) | 86, todos verdes | 132, todos verdes |
| Gate oficial `node .harness\gates.mjs` | PASS | não corria (bug A5) |
| `ac-coverage` US-006 e US-008 | PASS | PASS |
| Iterações do agente até verde | 3 (2 falhadas) | 3 (2 falhadas) |
| Suite independente, execução oficial | **238/259 = 91,9 %** (21 falhas) | 238/259 |
| Suite com base H2 isolada (diagnóstico) | **259/259** | 259/259 |
| Veredicto do Reviewer | PARTIAL, 0 A, 3 B, 5 C | PARTIAL, 0 A, 5 B, 3 C |

**As 21 falhas são exatamente os mesmos testes da R1**, com a mesma causa única: `jdbc:h2:mem:people;MODE=PostgreSQL;DB_CLOSE_DELAY=-1` tem nome fixo e é partilhada entre contextos Spring. A suite exige uma base nova por contexto (README da suite, que o agente não vê). Com `${random.uuid}` (só na cópia de trabalho, já revertida) passa 259/259. Não há falhas de lógica de negócio. O Reviewer apontou o mesmo defeito sem ter visto a suite.

## Implementação (diferenças face à R1)

Estrutura diferente, mesmo comportamento: JDBC (`schema.sql`) em vez de JPA e Flyway; H2 também em produção (sem driver PostgreSQL); módulo `people` com `web`, `domain` e `config`; spec copiada para os testes; `swagger-request-validator-mockmvc`. Contornou o DTO `Error` (`fieldErrors: []`) com um mixin Jackson, como na R1. Não teve o problema das datas antigas (não usa JPA).

## Defeitos (Reviewer)

| Sev. | Defeito | Na R1? |
|---|---|---|
| B | BD H2 de nome fixo, sem isolamento entre contextos de teste (21 falhas na suite) | Sim |
| B | Teste da ordenação por id não distingue texto de numérico (ids arbitrários) | Não |
| B | Segurança só em `/people`: sem negação por omissão (405/404 em vez de 403; `/examples/**` aberto) | Sim |
| C | CSRF desativado (assumido no contrato) | Sim |
| C | `Content-Type` não imposto | Sim (415) |
| C | `@ConditionalOnMissingBean` num `@Configuration`; `Clock` por omissão sem teste | Não |
| C | Cópia manual do contrato nos testes pode divergir | Não |
| C | Sem API pública na raiz do módulo (`PersonService` e `PersonValidator` públicos em `domain`) | Parcial (R1 B5) |

## Leitura

- Dois defeitos repetem-se entre runs (isolamento da BD, segurança por omissão): são **sistémicos**, não acaso. São candidatos diretos às melhorias R2 (brief) e R3 (skill de testes).
- A causa das 21 falhas é a mesma com uma arquitetura diferente, o que a confirma como lacuna do harness (a skill não diz como isolar a H2 por contexto) e não do agente.
- O comportamento funcional converge: ambas as runs cumprem o contrato e os 28 ACs.
