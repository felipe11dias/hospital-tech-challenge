# ADR-007 — JWT RS256 emitido pelo agendamento e verificado pelo histórico

- **Status**: Aceita
- **Data**: 2026-12-16
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** O agendamento troca usuário e senha (Basic) por um JWT RS256 assinado com a chave privada; o histórico o verifica só com a chave pública.

## Contexto

O enunciado pede "autenticação básica com Spring Security" para que cada tipo de usuário tenha
acesso controlado. Dois serviços expõem API (agendamento e histórico) e precisam reconhecer o
mesmo usuário e o mesmo perfil, mas o histórico não tem — nem pode ter — o cadastro de usuários
(ADR-001, Princípio IV).

## Decisão

O **agendamento** é o emissor. O cliente troca usuário e senha, por **HTTP Basic**, em
`POST /api/v1/auth/token`, por um **JWT assinado com chave privada RSA (RS256)**. Todas as demais
operações, nos dois serviços, usam `Authorization: Bearer <token>`. O **histórico** verifica o
token só com a **chave pública**.

| Claim | Conteúdo |
| --- | --- |
| `sub` | login do usuário |
| `uid` | identificação do usuário (para a autoria por referência, ADR-013) |
| `roles` | lista com um único perfil, sem prefixo: `MEDICO`, `ENFERMEIRO` ou `PACIENTE` |
| `pacienteId` | identificação do paciente — **somente** para o perfil PACIENTE |
| `iss` | `agendamento-service` |
| `exp` | 1 hora após a emissão |

Como isso se encaixa na Arquitetura Limpa do agendamento (ADR-002):

- O HTTP Basic é o filtro do Spring Security, configurado em
  `infrastructure/api/rest/spring/security`, numa cadeia própria para `/api/v1/auth/token`. O
  `UserDetailsService` dessa cadeia não lê o banco: ele pergunta à porta `ICredencialReader`,
  ligada em `infrastructure/main` ao `AuthController.credencialDe(login)` →
  `CarregarCredencialUseCase`.
- A emissão é `EmitirTokenUseCase` → `ITokenGateway` (porta da aplicação) → `TokenGateway`
  (adapter, traduz `Usuario` em claims) → `ITokenEncoder` → `JwtTokenEncoder`
  (`infrastructure/token/jwt`, Nimbus). O núcleo não sabe que o token é JWT.
- As demais rotas usam uma segunda cadeia, stateless, com OAuth2 Resource Server; o conversor de
  authorities recoloca o prefixo `ROLE_` que o claim não carrega.

No histórico (camadas, ADR-003) é o desenho direto do Spring: `security/SecurityConfig` com Resource
Server e `NimbusJwtDecoder.withPublicKey(...)`.

## Alternativas consideradas

**HTTP Basic em todas as chamadas.** Recusada: senha em cada requisição, e o histórico
precisaria do cadastro de usuários do agendamento — violação direta do Princípio IV.

**HS256 com segredo compartilhado** (como o `JWT_SECRET` da referência da Fase 2). Recusada aqui:
o segredo existiria nos dois serviços, e quem pode verificar passaria a poder emitir. Com RSA, o
histórico só verifica (Fase 3, Segurança, Aula 3: criptografia assimétrica; Aula 2: JWT com par
de chaves gerado por OpenSSL).

**Servidor de autorização dedicado (Keycloak, Spring Authorization Server).** Recusada por
desproporção: um quarto componente e um fluxo de consentimento para três perfis fixos (ADR-001).

## Consequências

- "Autenticação básica com Spring Security" é cumprida literalmente, na única operação em que a
  senha aparece.
- O histórico funciona mesmo com o agendamento fora do ar: só precisa da chave pública.
- Não há revogação: um token vazado vale até expirar (1 hora). Aceito no escopo.
- O par de chaves é o único passo manual antes de subir o ambiente (F6), e o agendamento falha
  ao iniciar sem a chave privada, em vez de emitir tokens não verificáveis.
- `pacienteId` do token é a única fonte de verdade sobre qual paciente o usuário pode ver (F5).

## Referências

- Fase 3, Segurança: [Aula 1](../referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-01-fundamentos-de-seguranca-em-aplicacoes.pdf) (p. 8–17: `UserDetailsService` e BCrypt); [Aula 2](../referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-02-autenticacao-e-autorizacao.pdf) (p. 6–8: assinatura com chave privada e verificação com a pública; p. 10: par RSA com OpenSSL); [Aula 3](../referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-03-introducao-a-criptografia.pdf) (p. 5–8: criptografia assimétrica).
- Normas: [RFC 7519](../referencias/normas/rfc7519.txt) (JWT), [RFC 7515](../referencias/normas/rfc7515.txt) (JWS), [RFC 7518](../referencias/normas/rfc7518.txt) (RS256).
- Projeto de referência: [`spring-security-7`](../referencias/projetos/spring-security-7/README.md) (Spring Boot 4: Basic, BCrypt, JWT como *resource server*).
