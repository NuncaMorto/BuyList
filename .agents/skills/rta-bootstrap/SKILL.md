---
name: rta-bootstrap
description: Configura projetos no Dia 0 em múltiplas stacks (Web, Mobile, Server e Verilog/SystemVerilog), definindo estrutura modular enxuta, automação de lint/format/typecheck/simulação, baseline de CI/segurança e geração de `.agents/PROJECT_MAP.md`. Ativar ao iniciar repositórios, adicionar novas stacks ou padronizar scripts e pipelines iniciais.
---

# rta-bootstrap — Setup Dia 0 Multi-Stack

## Objetivo
Estabelecer fundação determinística, verificável e barata em tokens desde o commit 1. Evitar boilerplate especulativo; criar apenas diretórios e configs exigidos pela stack ativa.

## Fluxo Obrigatório (Dia 0)
1. **Identificar stack(s) e restrições**:
   - Mapear runtime, linguagem, toolchain, alvos de deploy/síntese e critérios de aceite.
   - Rejeitar dependências sem justificativa clara; preferir biblioteca padrão ou toolchain nativa.
2. **Criar estrutura modular enxuta**:
   - Separar código-fonte, testes, scripts de automação e infraestrutura.
   - Evitar hierarquias profundas (`> 4` níveis) e pastas vazias.
   - Consultar [architecture-checklist.md](./references/architecture-checklist.md) para layout e gates por stack (Web, Mobile, Server, Verilog).
3. **Fixar reprodutibilidade no commit 1**:
   - Versionar `lockfiles` (`package-lock.json`, `pnpm-lock.yaml`, `uv.lock`, `Cargo.lock`, `gradle.lockfile`, etc.) e versão de runtime/toolchain (`.nvmrc`, `.python-version`, `rust-toolchain.toml`, `flake.nix` ou container).
   - Configurar `.gitignore` estrito para artefatos de build, caches, ondas (`*.vcd`, `*.fst`), dumps e `.env*`.
   - Fornecer `.env.example` apenas com chaves vazias/descritivas, nunca valores reais.
4. **Ativar qualidade automática desde o commit 1**:
   - Expor comandos únicos e previsíveis (`Makefile`, `package.json`, `justfile` ou scripts): `lint`, `format`, `typecheck`, `test`, `build`.
   - **Web**: ESLint/Biome + formatter + TypeScript `strict: true` + orçamento de bundle (`LCP/INP/CLS` e `code splitting` planejados).
   - **Mobile**: lint nativo/framework + static analysis + config de release com shrinker (`R8/ProGuard`), `Keystore/Keychain` e verificação de `process death`/`offline-first`.
   - **Server**: linter + formatter + typecheck + runner de testes + estrutura de migrations versionadas + cliente HTTP/DB com timeouts explícitos.
   - **Verilog/SystemVerilog**: `verilator --lint-only -Wall`, `iverilog` ou `verilator` para simulação auto-verificável, `yosys` para checagem de síntese e separação estrita `rtl/` vs `tb/`.
5. **Configurar baseline de CI e segurança**:
   - Pipeline mínimo bloqueante: `install (frozen lockfile)` -> `lint/format` -> `typecheck` -> `test/sim` -> `security audit`.
   - Adicionar varredura de segredos e checagem de vulnerabilidades em dependências no CI.
   - Aplicar `least privilege` em permissões de workflow (`permissions: contents: read`).
6. **Gerar mapa do projeto para agentes**:
   - Executar `python scripts/gen_project_map.py` para gerar/atualizar `.agents/PROJECT_MAP.md`.
   - Registrar no bloco `RTA:LOCAL-OVERRIDE` de `AGENTS.md` apenas regras exclusivas do repositório que não estejam cobertas pelas skills padrão.

## Regras de Corte
- Não criar microserviços, monorepos complexos ou camadas de abstração sem demanda comprovada.
- Não adiar lint, typecheck ou simulação para "depois do MVP".
- Não commitar arquivos gerados, caches, segredos ou exemplos com credenciais fictícias que acionem scanners de segredos.

## Verificação de Saída
- Todos os comandos de verificação (`lint`, `format`, `typecheck`, `test`/`sim`) rodam localmente em clean checkout.
- `.agents/PROJECT_MAP.md` existe, reflete a árvore atual e lista comandos reais.
- Checklist da stack em [architecture-checklist.md](./references/architecture-checklist.md) validado sem lacunas críticas.
