# AGENTS.md — RuleThemAll

Instruções operacionais para agentes de engenharia. Seguir na íntegra; priorizar precisão, custo mínimo de tokens e verificação objetiva.

## 1. Protocolo de Economia de Tokens
- Ler `.agents/PROJECT_MAP.md` antes de qualquer busca ou edição. Se ausente ou desatualizado, gerar via `python scripts/gen_project_map.py`.
- Nunca carregar arquivos inteiros por padrão: localizar símbolo com grep/ripgrep e ler apenas o range de linhas necessário.
- Agrupar leituras e verificações independentes em chamadas paralelas.
- Delegar varreduras amplas (múltiplos módulos, logs longos, buscas cross-repo) a subagentes com escopo fechado e resumo estruturado.
- Carregar no máximo 1–2 skills por tarefa; abrir `./references/*.md` apenas sob demanda (progressive disclosure).
- Produzir diffs mínimos, atômicos e focados na tarefa; evitar reescrever arquivos estáveis.

## 2. Invariantes de Arquitetura e Qualidade
- Separar responsabilidades: fronteira de entrada fina, núcleo de domínio coeso, infraestrutura/I/O isolados.
- Manter módulos pequenos, interfaces explícitas e dependências unidirecionais; evitar abstrações especulativas.
- Tipagem estrita, lint e formatação verdes desde o primeiro commit; proibir `dead code`, imports órfãos e flags zumbis.
- Otimizar apenas `hot paths` ou `critical path` comprovados por medição; preservar comportamento com testes de caracterização antes de refatorar.
- Tratar erros de forma explícita e determinística; nunca silenciar exceções nem ocultar falhas de simulação/síntese.

## 3. Invariantes de Segurança
- Validar e sanitizar toda entrada em fronteiras de confiança (HTTP, CLI, IPC, arquivos, DB, parâmetros de build).
- Zero segredos, credenciais, chaves privadas ou tokens reais em código, configs versionadas, testes, comentários ou logs.
- Aplicar `least privilege` em permissões, tokens, queries (`RBAC/RLS`) e pipelines de CI.
- Fixar versões com `lockfiles` e revisar dependências antes de introduzir pacotes externos.
- Nunca expor stack traces, segredos ou PII em respostas de erro ou telemetria.

## 4. Gate de Verificação Obrigatória
Antes de concluir qualquer alteração:
1. Executar lint, format check e typecheck da stack afetada.
2. Rodar testes unitários/integração ou simulação/lint RTL (`Verilator`, `Yosys`, testbench auto-verificável) cobrindo o diff.
3. Revisar o diff completo: zero placeholders, zero segredos, zero regressão fora do escopo.
4. Atualizar `.agents/PROJECT_MAP.md` se a estrutura de diretórios, stacks ou comandos mudou.
5. Nunca declarar concluído sem evidência real de execução dos comandos aplicáveis.

## 5. Tabela de Roteamento de Skills
Ativar somente a(s) skill(s) correspondente(s) em `.agents/skills/<nome>/SKILL.md`:

| Skill | Quando ativar |
| --- | --- |
| `rta-bootstrap` | Setup Dia 0, estrutura inicial, CI, lint/typecheck/simulação e geração de `.agents/PROJECT_MAP.md`. |
| `rta-token-ops` | Higiene de contexto, progressive disclosure, controle de diff e auditoria de orçamento de tokens. |
| `rta-refactor-opt` | Refatoração estrutural, remoção de `dead code`, redução de acoplamento e otimização de `hot paths`. |
| `rta-security` | Modelagem de ameaças, hardening de fronteiras, segredos, `lockfiles`, supply-chain e revisão pré-release. |
| `rta-web` | Frontend/fullstack Web: `SSR/CSR`, `LCP/INP/CLS`, `code splitting`, acessibilidade, XSS/CSRF e `CSP`. |
| `rta-mobile` | Apps Android/iOS/cross-platform: `offline-first`, `process death`, `jank/ANR`, `R8/ProGuard` e `Keystore/Keychain`. |
| `rta-server` | APIs e backends: SQL/migrations, `idempotency`, `RBAC/RLS`, `backpressure`, `circuit-breaker` e observabilidade. |
| `rta-verilog` | RTL Verilog/SystemVerilog: `always_ff`/`always_comb`, `latch`, `FSM`, `CDC`/`RDC`, `critical path`, `BRAM/DSP/LUT` e `SVA`. |

<!-- RTA:LOCAL-OVERRIDE:START -->
## Regras Locais do Projeto (BuyList)
- **Mapa & Economia de Tokens**: leia `.agents/PROJECT_MAP.md` antes de buscar arquivos; evite ler `app/build/` ou `buylist-core/target/`.
- **Stack**: Android nativo **Kotlin 2.1 + Jetpack Compose (Material 3 Expressive `1.5.0-alpha04`, `MaterialExpressiveTheme`, `MotionScheme.expressive()`) + Room 2.6.1 + Coil 3** integrado com **Rust (`buylist-core`)** via **UniFFI `0.29.4` + Gobley `0.3.7`** (NDK `29.0.14206865`, `minSdk 26`, `targetSdk 35`).
- **Arquitetura**:
  - `buylist-core/` (Rust): limpeza de URL, detecção das 12 lojas prioritárias, HTTP fetch em 2 etapas (Chrome Mobile → link-preview UA `WhatsApp/`), extração em cascata (JSON-LD → Open Graph + `og:description` → adaptadores de loja → heurística/slug), filtros anti-título/logo genérico e regras puras de recorrência.
  - `core-ffi/`: módulo ponte Gobley/UniFFI (`GobleyHost.current.rustTarget` para testes multiplataforma).
  - `app/`: Room offline-first como SSOT (`OfflineBuyListRepository`), `UniFfiCoreBridge` + `WebViewProductExtractor` (Camada 2 off-screen que bloqueia deep links e aborta limpo em login/CAPTCHA — **nunca** tentar burlar CAPTCHA/login), `ShareIntentParser` (preserva título/preço compartilhados) e UI Material 3 Expressive.
- **Armadilhas conhecidas (não repetir)**:
  - Não usar destructuring declaration no top-level de `.gradle.kts` (`val (a, b) = ...` quebra o compilador K1 do Gradle 8.10).
  - Não criar `buylist-core/rust-toolchain.toml` (quebra builds offline locais); manter o pin `toolchain: "1.99.1"` apenas nos workflows `.github/workflows/*.yml` (compatibilidade com Gobley `0.3.7`).
  - Manter `is_partial = title.is_none() || price_cents.is_none()` no parser Rust (contrato dos testes); usar `needs_enrichment` / `needsWebViewFallback` para checar também `image_url`.
  - Nunca commitar `local.properties`, `keystore.properties`, `*.jks`, `org.gradle.java.home` em `gradle.properties` nem e-mail pessoal (usar o `noreply` já configurado em `git config --local`).
- **Releases**: dar `git tag -a vX.Y.Z -m "..." && git push origin vX.Y.Z` dispara `.github/workflows/release.yml`, que testa, assina o APK com os GitHub Secrets (`BUYLIST_KEYSTORE_*`) e publica no GitHub Releases.
- **Seleção Automática de Execução (vale junto da recomendação abaixo)**: ao receber uma tarefa, avaliar automaticamente a dificuldade/escopo e já escolher e executar o melhor modo — sem exigir que o usuário troque manualmente de modelo ou nível de esforço:
  - **Sozinho (direto)** para tarefas pontuais/foco único; **Orquestrador (subagentes com modelo/esforço proporcional)** para tarefas médias/multietapa; **Swarm / workers paralelos** para frentes independentes grandes; e **fallback para Claude** (via worker/orquestração disponível ou handoff imediato com contexto pronto) se a cota/capacidade do Gemini acabar.
- **Recomendação de Chat, Modelo e Modo de Trabalho**: **sempre** incluir ao final de respostas (ao receber nova tarefa, planejar ou sugerir próximos passos) uma recomendação curta (orientação opcional, sem bloquear execução nem exigir troca manual) indicando:
  1. **Chat:** continuar no **chat atual** (mesmo escopo/contexto útil; `/compact` se estiver longo) **ou** abrir **novo chat** (mudança de escopo/módulo ou contexto saturado).
  2. **Modelo:** **rápido/leve** (ajustes pontuais, docs, tarefas mecânicas), **intermediário** (features/bugs comuns) ou **avançado / raciocínio alto** (arquitetura, Rust/FFI, bugs difíceis ou refatorações amplas).
  3. **Modo / Comando:** **orchestrator direto** (tarefas focadas/sequenciais), **`/swarm`** ou **`/teamwork`** (frentes/módulos paralelos independentes), **`/boost`** (problemas complexos com análise profunda e verificação rigorosa), **`/plan`** ou **`/grill-me`** (alinhar design/plano antes de codar) ou **`/goal`** (execução longa até concluir tudo).
<!-- RTA:LOCAL-OVERRIDE:END -->
