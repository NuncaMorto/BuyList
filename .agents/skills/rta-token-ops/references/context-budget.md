# Orçamento de Contexto e Protocolo de Compactação

Referência complementar da skill `rta-token-ops`.

## 1. Orçamento de Arquivos RuleThemAll

| Artefato | Teto de Tamanho | Regra de Conteúdo |
| --- | --- | --- |
| `AGENTS.md` | `<= 4.200` bytes | Invariantes globais, protocolo de tokens, gate de verificação, tabela de roteamento e bloco `RTA:LOCAL-OVERRIDE`. |
| `.agents/skills/*/SKILL.md` | `<= 5.500` bytes | Regras imperativas, fluxo operacional e ponteiros relativos para `./references/*.md`. |
| `.agents/skills/*/references/*.md` | Enxuto (ideal `<= 8.000` bytes) | Checklists técnicos, matrizes de decisão, padrões e comandos de verificação carregados sob demanda. |
| `.agents/PROJECT_MAP.md` | Enxuto (ideal `<= 6.000` bytes) | Árvore resumida, stacks detectadas, entrypoints e comandos reais. |

## 2. Estratégia de Progressive Disclosure (3 Camadas)
1. **Camada 0 (Sempre carregada)**: `AGENTS.md` + `.agents/PROJECT_MAP.md` (~2k–3k tokens combinados).
2. **Camada 1 (Por tarefa)**: 1 ou 2 `SKILL.md` diretamente ligadas ao domínio da mudança.
3. **Camada 2 (Sob demanda)**: `./references/*.md` e ranges específicos de código-fonte apenas quando a Camada 1 exigir.

Nunca pular para leitura integral de diretórios antes de esgotar Camada 0 + grep direcionado.

## 3. Heurísticas de Economia em Ferramentas
- **Busca de código**: usar regex específica com filtro de extensão/diretório; limitar resultados antes de abrir arquivos.
- **Leitura de arquivo**: ler janela de 40–120 linhas ao redor do símbolo encontrado; expandir somente se houver dependência imediata.
- **Execução de testes/builds**:
  - Rodar primeiro o teste direcionado ao módulo alterado; rodar a suíte completa no gate final.
  - Usar flags silenciosas/concisas (`pytest -q --tb=short`, `cargo test -q`, `vitest run --reporter=dot`, `verilator --lint-only -Wall`).
- **Logs e diffs**: inspecionar `git diff --stat` antes de `git diff`; filtrar saídas longas para mostrar apenas falhas.
- **Subagentes**: delegar qualquer leitura que exija inspecionar `> 5` arquivos desconhecidos ou cruzar múltiplos subsistemas; exigir resposta em bullets curtos (`caminho:linha — fato`).

## 4. Gatilhos de Atualização de `PROJECT_MAP.md`
Atualizar com `python scripts/gen_project_map.py` quando ocorrer:
- Adição/remoção de diretório de primeiro ou segundo nível relevante.
- Inclusão de nova stack, toolchain ou serviço.
- Alteração de scripts de build, lint, typecheck, teste ou simulação.
- Divergência observada entre o mapa e o workspace real.

Ignorar atualização quando:
- Alterações forem internas a arquivos existentes sem mudar estrutura ou comandos.

## 5. Checklist de Auditoria (`python scripts/audit_rta.py`)
Validar periodicamente e em todo PR que altere regras/skills:
1. Encoding UTF-8 sem BOM e quebras de linha LF (`\n`).
2. `AGENTS.md` dentro do teto (`<= 4.200` bytes), sem frontmatter YAML e com marcadores `<!-- RTA:LOCAL-OVERRIDE:START -->` e `<!-- RTA:LOCAL-OVERRIDE:END -->`.
3. Frontmatter YAML válido em cada `SKILL.md`: `name` ASCII minúsculo igual ao nome da pasta e `description` em terceira pessoa.
4. Cada `SKILL.md` dentro do teto (`<= 5.500` bytes).
5. Todos os links markdown relativos em `SKILL.md` resolvem para arquivos existentes em `./references/*.md`.
6. Ausência de placeholders, segredos ou texto repetido entre `AGENTS.md` e skills.

## 6. Compactação de Sessão Longa
Quando a conversa acumular muitas iterações ou múltiplas subtarefas:
- Consolidar decisões arquiteturais, arquivos alterados e testes já executados em um resumo curto.
- Descartar hipóteses descartadas e logs antigos; manter apenas estado atual, pendências e comandos de verificação.
- Em tarefas multi-etapa longas, preferir reiniciar o foco com o mapa atualizado em vez de arrastar histórico obsoleto.
