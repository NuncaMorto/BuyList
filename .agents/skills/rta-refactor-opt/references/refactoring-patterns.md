# Padrões de Refatoração e Limpeza

## 1. Testes de Caracterização
Objetivo: congelar comportamento atual (inclusive peculiaridades esperadas por consumidores) antes de mover código.

1. Identificar ponto de entrada mais estreito que encapsula a unidade alvo.
2. Substituir apenas fronteiras externas não determinísticas (relógio, rede, RNG, filesystem externo).
3. Registrar saídas atuais para casos nominais, limites, nulos e erros (golden assertions).
4. Rodar e confirmar determinismo (execução repetida sem flakiness).
5. Proibir alteração nos testes de caracterização durante a refatoração estrutural; falha indica regressão ou mudança inadvertida de contrato.

## 2. Strangler Pattern (Migração Progressiva)
Usar em módulos grandes, críticos ou com alto risco de regressão.

1. **Interceptar**: colocar fachada, adaptador ou roteador na fronteira do legado.
2. **Construir**: implementar a nova fatia isolada atrás da mesma interface.
3. **Validar paridade**: rodar shadow execution ou testes duplos comparando saída legado vs. novo.
4. **Redirecionar**: migrar chamadores ou tráfego por fatia (rota, tenant ou caso de uso) com rollback simples.
5. **Desligar**: remover código legado e adaptadores temporários quando 100% dos chamadores migrarem.

## 3. Refatorações Atômicas
Aplicar uma transformação por passo, sempre com testes verdes entre passos:

- **Extract Function / Module**: isolar bloco coeso com nome descritivo e entradas explícitas.
- **Inline**: remover indirection que não agrega abstração nem reutilização real.
- **Introduce Parameter Object**: agrupar parâmetros que sempre viajam juntos em estrutura tipada.
- **Replace Conditional with Dispatch / Polymorphism**: trocar cadeias longas de `if/switch` por mapa de handlers ou interface coesa.
- **Branch by Abstraction**: introduzir interface sobre implementação atual, plugar nova implementação em paralelo, trocar o binding e remover a antiga.
- **Split Phase**: separar parsing/validação, regra de negócio e formatação/persistência em estágios puros.

## 4. Redução de Acoplamento
- **Ciclos de importação**: mover tipos/contratos compartilhados para módulo folha sem dependências de volta.
- **Estado global mutável**: encapsular estado em instância explícita passada via construtor ou argumento.
- **Feature Envy**: mover função para perto dos dados que ela mais manipula.
- **Fronteiras de dados**: evitar vazamento de modelos de banco/ORM ou DTOs de terceiros para o domínio central.
- **Interfaces estreitas**: depender apenas dos métodos efetivamente usados pelo chamador (Interface Segregation).

## 5. Remoção Segura de Dead Code e Dependências
1. **Detecção estática**: buscar referências via LSP/AST, cobertura de testes e análise de exports não utilizados.
2. **Checagem de uso indireto**: inspecionar strings de rota, registro de plugins, serialização, reflection, webhooks, jobs agendados e scripts de CI.
3. **APIs públicas**: marcar como deprecated com aviso e janela de remoção antes de deletar, salvo mudança major autorizada.
4. **Limpeza de pacotes**: remover dependências diretas não importadas, regenerar `lockfiles` e rodar build/test completo para validar transitivas.
5. **Higiene final**: apagar feature flags encerradas, código comentado e arquivos temporários órfãos.

## 6. Critérios para Não Refatorar
- Código estável que não precisa ser tocado para entregar a demanda.
- Ausência total de forma de verificar comportamento (criar caracterização primeiro).
- Tentativa de "generalizar para o futuro" sem segundo caso de uso concreto (Rule of Three).
