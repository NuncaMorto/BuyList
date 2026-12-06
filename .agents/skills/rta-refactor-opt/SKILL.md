---
name: rta-refactor-opt
description: Orienta refatoração segura, remoção de dead code e otimização de performance baseada em evidências. Ativar ao reestruturar módulos, reduzir acoplamento, eliminar código ou dependências ociosas e investigar gargalos de latência, CPU, memória ou I/O.
---

# Refatoração e Otimização

## Regras Invioláveis
- Medir antes de otimizar: registrar baseline (p50/p95/p99, throughput, CPU, memória ou queries) antes de editar código.
- Caracterizar antes de refatorar: travar comportamento observável com testes de caracterização antes de alterar estrutura.
- Separar refatoração de feature: nunca misturar mudança funcional com reorganização estrutural no mesmo patch.
- Executar passos atômicos: cada alteração mantém build e testes verdes; reverter se escopo vazar.

## Fluxo de Refatoração Segura
1. Mapear contratos públicos, efeitos colaterais e invariantes do módulo alvo.
2. Adicionar testes de caracterização cobrindo entradas válidas, bordas e erros quando cobertura for insuficiente.
3. Escolher técnica compatível com o risco:
   - Escopo local: extração incremental, rename, inline ou parameter object.
   - Módulo crítico/legado: `strangler pattern` com fachada e migração progressiva.
4. Aplicar uma transformação estrutural por vez e rodar a suíte relevante após cada passo.
5. Remover `dead code`, feature flags encerradas e dependências órfãs somente após paridade validada.

## Fluxo de Otimização de Hot Paths
1. Reproduzir gargalo com workload representativo e definir meta objetiva (SLO).
2. Rodar `profiling` (CPU flamegraph, alocações, I/O, query plan) para identificar `hot paths` reais.
3. Classificar causa raiz: complexidade algorítmica, alocações em loop quente, N+1/I/O excessivo, contenção de lock ou serialização.
4. Otimizar primeiro o maior componente de latência/custo (lei de Amdahl), com a menor complexidade adicional possível.
5. Re-medir com o mesmo `benchmark` e ambiente; descartar mudança se o ganho não justificar o custo de manutenção.

## Redução de Acoplamento e Limpeza
- Quebrar dependências circulares extraindo contratos mínimos (interfaces/tipos compartilhados) sem criar abstrações especulativas.
- Eliminar estado global mutável; injetar dependências explicitamente nas fronteiras.
- Dividir módulos "Deus" por coesão de domínio e ritmo de mudança, reduzindo fan-in e fan-out.
- Antes de remover `dead code`: verificar chamadas dinâmicas (reflection, DI, rotas, CLI, exports públicos e scripts de build).
- Auditar dependências: remover pacotes sem uso e consolidar bibliotecas com função duplicada, atualizando `lockfiles`.

## Sinais de Parada
- Não refatorar código estável fora do escopo da tarefa atual.
- Não iniciar rewrite big-bang sem testes de paridade e plano de rollback.
- Não otimizar fora do `hot path` medido.

## Critério de Conclusão
- Build, lint e testes de caracterização/regressão verdes.
- Diff limpo sem mistura de refatoração com mudança comportamental.
- Para otimização: comparativo `antes vs. depois` com comando de `benchmark` e métrica registrada.

## Referências
- Padrões de caracterização, `strangler pattern`, desacoplamento e limpeza: [refactoring-patterns.md](./references/refactoring-patterns.md)
- Protocolo de medição, `profiling` e triagem de gargalos: [performance-triage.md](./references/performance-triage.md)
