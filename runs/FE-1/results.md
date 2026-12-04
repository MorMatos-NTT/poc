# FE-1: resultados do frontend (2026-12-04)

Primeira geração do frontend de teste. Ponto de partida: tag `base-fe`. Resultado do agente: tag `fe-1-output`. Prompt: `prompt.md`. Agente `Frontend` em contexto novo; revisão com `Reviewer` em contexto novo. Sem medição de tokens e tempo.

## Resultados

| Verificação | Resultado |
|---|---|
| Testes do agente (Vitest) | 116, todos verdes |
| Gates `lint`, `test`, `build`, `no-handwritten-dtos`, `i18n-parity`, `ac-coverage` | PASS para US-006-FE e US-008-FE (reconfirmado pelo Lead) |
| ACs com teste qualificado (`US-xxx-FE/AC-nn`) | 16/16 e 21/21 |
| Iterações do agente | `lint` falhou 2 vezes, `test` 1 vez (erros do próprio agente), gates à 1.ª |
| Código de desenvolvimento no bundle de produção | Ausente (verificado pelo agente e pelo Lead) |
| Teste real através do proxy para o backend | OK: `GET /app/people/5` serve a SPA; `/people` sem utilizador dá 401; `registered` lê (200) e não escreve (403); `admin` cria (201); validação devolve 400 com `fieldErrors` |
| Reviewer | **PARTIAL**: 2 A, 3 B, 1 C |

## Defeitos (Reviewer)

| Sev. | Defeito |
|---|---|
| A | **F1** AC-08 (US-006-FE): a mensagem de sucesso provavelmente reaparece depois de reload ou de Voltar/Avançar (o router repõe `history.state`); os testes não simulam reload nem popstate |
| A | **F2** versão do Angular não está fixa (`^22.3.0`, instalado 22.3.2); a política exige 22.x exato. **Herdado do esqueleto do exemplo**, não introduzido pelo agente (instrução "mantém o pin") |
| B | **F3** `type="date"`: o `[value]` ligado a `(input)` pode apagar uma data parcialmente escrita num browser real (jsdom não mostra); verificar em Chrome e Firefox |
| B | **F4** `trim()` do JS vs. critério do backend para "em branco" (U+00A0, U+FEFF) |
| B | **F5** o formulário não cancela pedidos ao destruir o componente nem ao mudar de `:id`; AC-04 (fuso horário) sem teste em fuso diferente (o agente correu a suite em 2 fusos fora do código) |
| C | **F6** foco após "tentar de novo", `aria-required`, rota curinga, `track $index`, alvos de toque de 44 px, `@team/contracts` como `file:` |

## Leitura

- Cumpre o essencial: 37/37 ACs com teste, gates verdes, i18n, contrato, acessibilidade básica, ferramentas de desenvolvimento isoladas da produção.
- Os dois A não são falhas de lógica funcional: F1 é um comportamento de router que o ambiente de teste (jsdom) não reproduz; F2 vem do esqueleto do harness.
- **Achado para o harness:** o esqueleto `examples/frontend` viola a política de versão exata do Angular.
- O agente reportou achados relevantes: não existe regra de lint de texto fixo no esqueleto (criou uma), o `pt-PT` `mediumDate` confirmado (`10/12/1815`).
- Aviso: nos testes reais criou-se a pessoa "Grace Hopper" (id 2) na base em memória do backend em execução.
