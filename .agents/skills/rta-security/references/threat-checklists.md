# Checklists de Ameaças e Pré-Release

## 1. Matriz STRIDE Enxuta

| Categoria | Pergunta de Triagem | Controle Padrão |
| --- | --- | --- |
| Spoofing | Alguém pode se passar por outro usuário/serviço? | Autenticação forte, mTLS/HMAC em webhooks, validação estrita de emissor/audiência |
| Tampering | Dados em trânsito ou repouso podem ser alterados? | TLS, assinaturas/MAC, validação de schema no servidor, integridade de estado |
| Repudiation | Ações críticas deixam trilha auditável? | Log estruturado imutável com ator, timestamp UTC, recurso e resultado (sem PII/segredos) |
| Information Disclosure | Dados sensíveis vazam em resposta, erro ou log? | Redaction, erros genéricos, controle de acesso por objeto, criptografia adequada |
| Denial of Service | Entrada grande ou custosa derruba o serviço? | Limite de payload, rate limit, timeouts, paginação obrigatória, regex segura |
| Elevation of Privilege | Usuário comum alcança ação administrativa ou de outro tenant? | Verificação de role/ownership no servidor, `least privilege`, default deny |

## 2. Checklist de Entrada e Injeção
- [ ] Schema validado na fronteira (tipos estritos, limites de tamanho e quantidade de itens).
- [ ] Queries 100% parametrizadas; zero concatenação em SQL, NoSQL ou shell.
- [ ] Execução de subprocessos sem shell intermediário; argumentos passados como lista.
- [ ] Caminhos de arquivo normalizados e confinados ao diretório base (`path traversal` bloqueado).
- [ ] Requisições HTTP de saída protegidas contra `SSRF` (allowlist de domínios/IPs, bloqueio de loopback/link-local/metadata e redirecionamentos irrestritos).
- [ ] Proteção contra `mass assignment`: bind explícito apenas de campos permitidos.
- [ ] Deserialização restrita a formatos seguros (JSON/Protobuf); proibir deserialização arbitrária de objetos não confiáveis.
- [ ] Saída escapada/codificada por contexto; `Content-Type` explícito e `X-Content-Type-Options: nosniff`.

## 3. Checklist de Autenticação, Autorização e Criptografia
- [ ] Autorização verificada no servidor em toda leitura privada e operação mutável (proteção contra IDOR/BOLA).
- [ ] Senhas armazenadas com Argon2id, bcrypt ou scrypt (nunca MD5/SHA1/SHA256 puro).
- [ ] Comparação de tokens/HMAC feita em tempo constante (`constant-time compare`).
- [ ] JWT validado com algoritmo fixo (rejeitar `none` e confusão RS256/HS256), `exp`, `iss` e `aud`.
- [ ] Cookies de sessão com `HttpOnly`, `Secure` e `SameSite` apropriado.
- [ ] Sem segredos, chaves privadas ou credenciais hardcoded em código, configs ou testes.
- [ ] Geração de tokens/nonces usando CSPRNG da plataforma (nunca `Math.random` ou PRNG comum).

## 4. Checklist de Supply Chain e Ambiente
- [ ] `lockfiles` atualizados, consistentes e usados com instalação determinística no CI.
- [ ] Scanner de vulnerabilidades (SCA) executado sem vulnerabilidades críticas/altas sem justificativa formal.
- [ ] Sem dependências órfãs ou pacotes recém-adicionados sem revisão de origem.
- [ ] Workflows de CI com permissões mínimas (`permissions` restrito) e actions críticas fixadas por SHA.
- [ ] Containers e processos rodando com usuário não-root e filesystem restrito quando suportado.

## 5. Checklist de Erros, Logs e Resiliência
- [ ] Erros externos não expõem stack trace, query, variáveis de ambiente ou caminhos internos.
- [ ] Logs filtram/mascaram `Authorization`, cookies, senhas, tokens e PII.
- [ ] Proteção contra log injection (sanitização de quebras de linha/controle ou uso de logger JSON estruturado).
- [ ] Timeouts explícitos em banco, HTTP, filas e locks; sem esperas infinitas.
- [ ] `fail-closed` confirmado em falhas de autenticação, autorização e verificação criptográfica.

## 6. Gate Pré-Release (10 Pontos)
1. Secret scan limpo no diff e no repositório.
2. Testes de autorização negativa (401/403) presentes para novos endpoints/comandos sensíveis.
3. Validação de entrada e limites de tamanho ativos nas novas fronteiras.
4. `lockfiles` íntegros e auditoria de dependências sem bloqueios críticos.
5. Configurações de produção separadas de desenvolvimento (debug desligado, CORS restrito).
6. Headers de segurança e TLS verificados em endpoints web/API.
7. Logs revisados sem vazamento de credenciais ou PII.
8. Rate limiting e `idempotency` verificados em operações sensíveis ou financeiras.
9. Plano de rotação de credenciais e rollback operacional conhecido.
10. Nenhuma exceção de segurança deixada sem aprovação explícita e prazo de correção.
