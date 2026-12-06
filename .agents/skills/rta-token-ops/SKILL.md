---
name: rta-token-ops
description: Gerencia higiene de contexto, progressive disclosure, atualização econômica de `.agents/PROJECT_MAP.md`, controle de diff e auditoria de orçamento de tokens via `python scripts/audit_rta.py`. Ativar quando o contexto crescer, antes de varreduras amplas, ao manter arquivos de regras/skills ou ao otimizar custo operacional de agentes.
---

# rta-token-ops — Higiene de Contexto e Orçamento de Tokens

## Objetivo
Maximizar sinal por token consumido. Evitar leitura redundante, explosão de contexto e manutenção cara de documentação operacional.

## Regras de Operação Econômica
1. **Mapa primeiro, código depois**:
   - Ler `.agents/PROJECT_MAP.md` no início da sessão para obter árvore resumida, stacks e comandos reais.
   - Não rodar `ls -R`, `find /` ou leituras exploratórias amplas se o mapa já responde onde está o módulo.
2. **Leitura cirúrgica**:
   - Usar grep/busca de símbolos para localizar linha exata antes de abrir arquivos.
   - Ler apenas o range de linhas relevante (`StartLine`/`EndLine`), nunca arquivos inteiros acima de ~150 linhas sem necessidade comprovada.
   - Evitar reler o mesmo trecho em turnos seguintes; manter notas mentais curtas de arquivo + linha + símbolo.
3. **Progressive disclosure**:
   - Carregar `AGENTS.md` sempre; carregar no máximo 1–2 `SKILL.md` pertinentes à tarefa.
   - Abrir `./references/*.md` somente quando a tarefa exigir detalhes daquela subárea.
   - Não injetar logs completos no contexto: filtrar apenas erro, stack relevante e comando executado.
4. **Paralelismo e delegação**:
   - Disparar leituras independentes e checagens read-only em paralelo no mesmo turno.
   - Delegar varreduras multi-arquivo, triagem de logs extensos ou pesquisa ampla para subagentes que retornem apenas lista estruturada (arquivo, linha, achado).
5. **Controle de diff**:
   - Editar apenas blocos contíguos necessários; evitar reformatar código não relacionado.
   - Preferir commits/mudanças atômicas fáceis de revisar e reverter.
   - Remover `dead code` descoberto no escopo sem ampliar a tarefa para refatoração global.

## Manutenção Barata de `.agents/PROJECT_MAP.md`
- Regenerar via `python scripts/gen_project_map.py` somente quando houver mudança estrutural real:
  - Novo diretório de topo, nova stack/linguagem, mudança de entrypoint ou novos comandos de build/test/lint.
- Não regenerar a cada edição trivial de arquivo interno.
- Manter o mapa conciso, determinístico e sem ruído de pastas ignoradas (`node_modules`, `.git`, `dist`, `build`, caches).

## Auditoria de Orçamento (`audit_rta.py`)
- Executar `python scripts/audit_rta.py` após editar `AGENTS.md`, skills ou referências.
- Limites padrão a preservar:
  - `AGENTS.md`: `<= 4.200` bytes UTF-8 sem BOM, LF (`\n`), sem YAML frontmatter, bloco `RTA:LOCAL-OVERRIDE` íntegro.
  - Cada `SKILL.md`: `<= 5.500` bytes UTF-8 sem BOM, LF (`\n`), frontmatter YAML válido (`name` idêntico à pasta, `description` em terceira pessoa).
  - Links relativos em `SKILL.md` apontando exclusivamente para `./references/*.md` existentes.
  - Zero placeholders, zero segredos e zero arquivos órfãos fora do orçamento.
- Para tabelas de orçamento detalhadas, heurísticas de corte e protocolo de compactação de sessão, consultar [context-budget.md](./references/context-budget.md).

## Sinais de Alerta (Ação Imediata)
- Mais de 3 leituras amplas seguidas sem edição -> parar, localizar símbolo exato com grep ou delegar a subagente.
- `SKILL.md` acima de 85% do teto de bytes -> mover exemplos, tabelas longas e checklists detalhados para `./references/*.md`.
- Contexto poluído por saídas de teste extensas -> filtrar com `--tb=short`, `-q`, `| Select-Object -First 40` ou redirecionar log e inspecionar só a falha.
