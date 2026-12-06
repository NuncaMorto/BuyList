# Triagem de Performance e Benchmarking

## 1. Protocolo de Medição (Baseline)
Nunca confiar em intuição para localizar gargalo.

1. Definir métrica primária alinhada ao impacto: latência (`p50`, `p95`, `p99`), throughput (req/s ou ops/s), uso de CPU, pico de RAM/GC ou queries por operação.
2. Fixar dataset e carga representativos (tamanho real, distribuição realista, cardinalidade real).
3. Executar warm-up antes da coleta em runtimes JIT (JVM, V8, .NET, PyPy).
4. Rodar múltiplas iterações e registrar mediana + dispersão (evitar amostra única).
5. Evitar microbenchmarks artificiais onde o compilador elimina código sem efeito observável (`dead-code elimination`).
6. Salvar comando exato e baseline antes de qualquer edição.

## 2. Matriz de Triagem de Gargalos

| Classe | Sintoma Típico | Ferramenta / Evidência | Alavanca Primária |
| --- | --- | --- | --- |
| CPU-bound | CPU saturada, latência cresce com carga | Flamegraph, profiler de CPU | Reduzir complexidade (`O(n^2)` -> `O(n log n)`/`O(n)`), evitar trabalho repetido, mover trabalho fora de loop |
| Memory / GC | Picos de latência, alto RSS, GC frequente | Heap snapshot, allocation profiler | Reduzir alocações em `hot paths`, streaming em vez de carregar tudo em RAM, reuso de buffers |
| Banco de Dados | Tempo dominante em queries, locks | `EXPLAIN ANALYZE`, slow query log | Eliminar N+1, adicionar índice composto adequado, projetar apenas colunas necessárias, paginar por cursor |
| I/O e Rede | CPU baixa com latência alta | Distributed trace, timings de socket/disco | Batching, connection pooling, concorrência controlada, compressão, evitar round-trips sequenciais |
| Concorrência | Throughput estagna ao subir threads | Lock profiler, métricas de fila/pool | Reduzir seção crítica, sharding de locks, estruturas lock-free/imutáveis, backpressure |

## 3. Otimização de Hot Paths
- Aplicar lei de Amdahl: focar no trecho que consome maior fração do tempo total.
- **Algoritmo antes de micro-otimização**: trocar busca linear repetida por hash/índice traz ordens de grandeza antes de mexer em sintaxe.
- **Alocações em loops quentes**: pré-alocar coleções quando tamanho for conhecido; evitar concatenação repetida de strings e cópias defensivas desnecessárias.
- **Batching e Streaming**: agrupar chamadas de banco/API em lote; processar arquivos grandes em stream com uso constante de memória.
- **Caching disciplinado**:
  - Só cachear após medir hit rate potencial e custo de recomputação.
  - Exigir política explícita de expiração (TTL) ou invalidação e limite máximo de tamanho (LRU/LFU) para impedir OOM.
  - Prevenir cache stampede com singleflight/coalescing em chaves quentes.

## 4. Armadilhas Comuns
- **Otimização prematura**: complicar código frio que representa <1% do tempo total.
- **Cache sem limite**: memória cresce indefinidamente até derrubar o processo.
- **Paralelismo cego**: paralelizar tarefas muito pequenas adiciona overhead de agendamento e contenção, piorando p99.
- **Benchmark com dados triviais**: medir com 10 registros esconde custo quadrático que explode em 100.000.
- **Trocar correção por velocidade**: nunca relaxar consistência, validação ou segurança sem decisão explícita documentada.

## 5. Formato Mínimo de Relatório de Otimização
Registrar ao concluir:
- **Cenário e comando**: workload e comando reproduzível.
- **Antes vs. Depois**: métrica alvo (ex.: `p95: 420ms -> 85ms`, `queries/req: 52 -> 3`, `RAM pico: 1.2GB -> 240MB`).
- **Trade-off**: custo adicional de memória, complexidade ou invalidação introduzido.
