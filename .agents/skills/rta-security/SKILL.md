---
name: rta-security
description: Aplica threat modeling rápido, validação em fronteiras, proteção de segredos, least privilege e hardening de supply chain e tratamento de erros. Ativar ao implementar autenticação, autorização, parsing de entrada externa, integrações, manipulação de credenciais, troca de dependências ou auditoria pré-release.
---

# Segurança e Hardening

## 1. Threat Modeling Rápido
Antes de implementar ou alterar fluxo sensível, responder em 5 linhas:
1. **Ativos**: quais dados ou ações exigem proteção.
2. **Fronteiras (`trust boundaries`)**: onde dados não confiáveis entram (HTTP, CLI, arquivos, filas, webhooks, IPC).
3. **Ameaças prioritárias**: spoofing, tampering, vazamento de dados, DoS ou elevação de privilégio.
4. **Mitigação**: controle concreto no código/configuração.
5. **Verificação**: teste automatizado que prova o bloqueio do abuso.

## 2. Validação em Fronteiras e Anti-Injeção
- Tratar toda entrada externa como não confiável; validar tipo, formato, tamanho máximo e faixa na borda (`fail-closed`).
- Preferir `allowlist` sobre `denylist`.
- Usar queries parametrizadas/bindings; proibir interpolação de entrada em SQL, comandos de shell, templates ou LDAP.
- Evitar `shell=True` / invocação de shell; passar argumentos como array.
- Prevenir `path traversal`: resolver caminho canônico e verificar que permanece dentro do diretório base permitido.
- Prevenir `SSRF`: validar esquema (`https`), aplicar allowlist de hosts e bloquear IPs privados, loopback e link-local (incluindo redirecionamentos).
- Prevenir `XSS` e `ReDoS`: escapar saída conforme contexto (HTML/URL/JS) e evitar regex com backtracking catastrófico em entrada do usuário.

## 3. Zero Segredos em Código, Logs e Repositório
- Proibir credenciais, tokens, chaves privadas ou strings de conexão com senha em código, testes, fixtures ou histórico git.
- Injetar segredos via variáveis de ambiente ou secret manager em runtime; documentar apenas nomes de variáveis com placeholders neutros (ex.: `<SET_AT_RUNTIME>`).
- Redactar `Authorization`, cookies, tokens, senhas e PII em logs, traces e payloads de erro.
- Se segredo vazar: revogar e rotacionar imediatamente; remover do histórico não basta.

## 4. Controle de Acesso e Least Privilege
- Aplicar `default deny` e `least privilege` em usuários, tokens, roles de nuvem, permissões de arquivo e containers (rodar como usuário não-root).
- Validar autenticação e autorização (RBAC/ABAC + ownership contra IDOR/BOLA) no servidor em toda rota protegida ou mutação.
- Proteger endpoints críticos (login, recuperação de senha, pagamentos, webhooks) com rate limiting, verificação de assinatura e `idempotency`.

## 5. Supply Chain e Lockfiles
- Versionar `lockfiles` e instalar em modo congelado/determinístico em CI.
- Auditar novas dependências (origem, manutenção, typosquatting, permissões de install scripts).
- Rodar auditoria de vulnerabilidades (SCA) e manter dependências críticas atualizadas; remover pacotes sem uso.
- Fixar ações de CI e imagens base críticas por digest/SHA quando aplicável.

## 6. Tratamento Seguro de Erros
- Retornar mensagens genéricas ao cliente externo; registrar stack trace, SQL e caminhos internos apenas em log estruturado interno com correlation ID.
- Falhar fechado (`fail-closed`): nunca capturar exceção de validação, assinatura ou permissão e seguir o fluxo.
- Definir timeouts explícitos e limites de tamanho para uploads, payloads e chamadas externas.

## 7. Checklist Pré-Release
Antes de publicar ou abrir PR de área sensível, validar o checklist completo em [threat-checklists.md](./references/threat-checklists.md).
