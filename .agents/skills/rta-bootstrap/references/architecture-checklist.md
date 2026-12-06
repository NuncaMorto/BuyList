# Checklist de Arquitetura Dia 0 por Stack

Referência complementar da skill `rta-bootstrap`. Aplicar apenas as seções correspondentes às stacks presentes no repositório.

## 1. Estrutura Base Comum
- `src/` ou pasta idiomática da linguagem com módulos coesos por domínio/funcionalidade.
- `tests/` (ou testes co-localizados) com comando único de execução determinística.
- `scripts/` para tarefas repetitivas (setup, geração de artefatos, auditoria).
- `.github/workflows/` (ou CI equivalente) com `lockfiles` congelados e `permissions: contents: read`.
- `.env.example` documentando variáveis obrigatórias; `.env*` reais no `.gitignore`.
- `.agents/PROJECT_MAP.md` gerado por `python scripts/gen_project_map.py`.

## 2. Web (Frontend / Fullstack)
- **Layout**: `src/app/` (rotas e fronteira `SSR/CSR`), `src/features/` (domínio UI), `src/shared/` (primitivos puros, sem acoplamento de página).
- **Tooling**: TypeScript `strict: true`, `noUncheckedIndexedAccess: true`, ESLint/Biome, formatter determinístico.
- **Performance**: `code splitting` por rota configurado, análise de bundle disponível, metas iniciais de `LCP/INP/CLS` definidas.
- **Segurança**: headers de `CSP`, `X-Content-Type-Options`, política de cookies (`HttpOnly`, `Secure`, `SameSite`) e sanitização de HTML revisados no bootstrap.
- **Testes**: unitário (Vitest/Jest) + smoke E2E para fluxo crítico.

## 3. Mobile (Android / iOS / Cross-Platform)
- **Layout**: `ui/` (telas/estado visual), `domain/` (casos de uso puros), `data/` (cache local `offline-first`, rede, persistência).
- **Tooling**: lint estático (ktlint/detekt, SwiftLint, Dart analyzer ou ESLint/TS), build variants (`debug`/`release`) separadas.
- **Resiliência**: suporte a `process death` (restauração de estado), I/O fora da main thread (prevenção de `jank/ANR`), armazenamento seguro via `Keystore/Keychain`.
- **Release**: `R8/ProGuard` (ou strip/obfuscação equivalente) testado em build de release antes do primeiro envio.
- **Testes**: unitários de domínio/repositório sem emulador + teste instrumental/UI smoke.

## 4. Server (APIs / Workers / Dados)
- **Layout**: `transport/` (HTTP/gRPC/CLI fino), `domain/` (regras puras), `storage/` (repositórios, queries, migrations), `config/` (validação fail-fast no startup).
- **Tooling**: linter + formatter + typecheck estrito + testes de integração com banco efêmero/isolado.
- **Dados e Resiliência**: migrations versionadas e reversíveis, timeouts em toda chamada externa, estratégia de `idempotency` para mutações críticas, `backpressure` e `circuit-breaker` em integrações instáveis.
- **Segurança e Observabilidade**: autenticação/autorização (`RBAC/RLS`), rate-limit na borda, logs estruturados JSON sem PII/segredos, endpoints `/healthz` e `/readyz`.

## 5. Verilog / SystemVerilog (RTL / FPGA / ASIC)
- **Layout**:
  - `rtl/`: somente código sintetizável (`always_ff`, `always_comb`, sem delays `#`, sem `$display` fora de guardas de simulação).
  - `tb/`: testbenches auto-verificáveis, modelos comportamentais, assertions (`SVA`) e geradores de estímulo com seed fixo.
  - `constraints/`: pinagem, clocks e restrições de timing (`*.xdc`, `*.sdc`).
  - `scripts/`: alvos de lint, simulação, síntese e limpeza.
- **Tooling Commit 1**:
  - Lint: `verilator --lint-only -Wall --timing` (ou perfil compatível com a versão instalada) zerado sem warnings silenciosos.
  - Simulação: `verilator` ou `iverilog` + `vvp` retornando exit code `!= 0` em qualquer falha de checagem.
  - Síntese de sanidade: `yosys` verificando ausência de `latch` inferido e estimativa inicial de `BRAM/DSP/LUT`.
- **Disciplina RTL**: reset padronizado (com estratégia de `RDC`), fronteiras de clock documentadas (`CDC`), `FSM` separando lógica combinacional e registradores, e atenção precoce ao `critical path`.

## 6. Baseline de CI Mínimo
1. Checkout com histórico raso (`fetch-depth: 1`).
2. Instalação determinística via lockfile congelado (`--frozen-lockfile` / `npm ci` / `uv sync --frozen`).
3. Checagem de formatação e lint.
4. Typecheck ou lint RTL (`Verilator`).
5. Suíte de testes unitários/simulação auto-verificável.
6. Auditoria de dependências e scanner de segredos.
7. Opcional para repositórios com RuleThemAll: `python scripts/audit_rta.py`.
