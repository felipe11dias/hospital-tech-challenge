# Pesquisa e decisões — F1 Autenticação e perfis de acesso

**Plano**: [plan.md](plan.md) · **Spec**: [spec.md](spec.md) · **Data**: 2026-12-19

A spec não tem marcador `[NEEDS CLARIFICATION]`. As perguntas abaixo são de *como*: onde cada
peça mora sem furar a Arquitetura Limpa do agendamento (ADR-002) e as camadas do histórico
(ADR-003), e o que dá para provar nesta sprint. Cada uma tem decisão, motivo e alternativas.

## R1 — Onde mora o `UserDetailsService` e como ele chega ao núcleo

**Decisão.** `CredencialUserDetailsService` mora em
`infrastructure.api.rest.spring.security` e depende só de `ICredencialReader`, uma interface
funcional do mesmo pacote (`Optional<CredencialView> ler(String login)`). A ligação fica em
`infrastructure.main.CompositionConfig`: `login -> authController.credencialDe(login)`. O
`AuthController` (adapter) monta `CarregarCredencialUseCase` com o `UsuarioGateway`, que lê pelo
`IUsuarioDataSource`, implementado por `UsuarioDataSourceJpa` na persistência.

**Motivo.** É o desenho do ADR-007, e é o único que passa nas regras já existentes: `api` não
conhece `persistence` nem `main` (`api_nao_conhece_outros_modulos`), e o `adapter` não tem
anotação de framework (`frameworks_so_em_infrastructure`). Quem conhece as duas pontas é `main`.

**Alternativas.** `UserDetailsService` lendo o `JpaRepository` direto: fura o núcleo e quebra
`api_nao_conhece_outros_modulos`. `ICredencialReader` em `application.gateway`: a porta seria do
núcleo para uma necessidade que é só do Spring Security.

## R2 — Quem confere a senha

**Decisão.** O `DaoAuthenticationProvider` do Spring Security, com o `BCryptPasswordEncoder`
(custo 10) declarado como bean em `infrastructure.crypto.PasswordEncoderConfig`. A cadeia do
token recebe o `PasswordEncoder` por injeção, pelo tipo do Spring, sem importar o pacote
`crypto`. A porta `IPasswordEncoder` listada no ADR-002 **não é criada na F1**: nenhum caso de
uso cifra senha, porque usuários nascem por migração (spec, Out of Scope).

**Motivo.** Comparar hash é mecanismo do framework de autenticação, não regra de negócio. O
provider já trata FR-009: `hideUserNotFoundExceptions` (padrão `true`) devolve
`BadCredentialsException` nos dois casos, e ele compara a senha contra um hash fictício quando o
usuário não existe, o que aproxima o tempo de resposta dos dois casos.

**Alternativas.** Conferir a senha num caso de uso via `IPasswordEncoder`: duplicaria o
provider e obrigaria a reimplementar a proteção contra enumeração de usuários.

## R3 — Chaves RSA: quem carrega o quê

**Decisão.** O agendamento recebe **só a chave privada** (PKCS#8, por volume, propriedade
`hospital.jwt.chave-privada`, variável `JWT_PRIVATE_KEY`) e deriva dela a pública (`RSAPrivateCrtKey` traz módulo e
expoente público) para verificar os próprios tokens na segunda cadeia. O histórico recebe **só
a pública** (`hospital.jwt.chave-publica`, variável `JWT_PUBLIC_KEY`). Os dois montam o decodificador com validação de
assinatura, de `exp` e de `iss = agendamento-service`. O carregamento falha no início do
contexto se o arquivo faltar ou não for uma chave válida: o serviço não sobe (edge case da spec).

Agendamento: `JwtKeyConfig` em `infrastructure.token.jwt` cria os beans `JwtEncoder`
(`NimbusJwtEncoder` sobre um `RSAKey`) e `JwtDecoder` (`NimbusJwtDecoder.withPublicKey`). A
cadeia JWT recebe o `JwtDecoder` pelo tipo.

**Motivo.** Mantém o que o DAS do agendamento (6.3) e o README dizem — privada só no
agendamento, pública só no histórico — sem um segundo arquivo para manter em par. Validar o
emissor impede que um token de outro emissor com a mesma chave seja aceito.

**Alternativas.** Montar as duas chaves no agendamento: dois arquivos que precisam ser do mesmo
par, e um erro de montagem só aparece em produção. `spring.security.oauth2.resourceserver.jwt.public-key-location`
no histórico: funciona, mas não valida o emissor sem um decodificador próprio.

## R4 — Validade e relógio

**Decisão.** `EmitirTokenUseCase` recebe um `java.time.Clock` e calcula `emitidoEm` e
`expiraEm = emitidoEm + 1 h`. A validade é constante do caso de uso (FR-004). O `Clock` vem de
`CompositionConfig` (`Clock.systemUTC()`); os testes usam `Clock.fixed`.

**Motivo.** `Clock` é JDK, permitido em `application`. A regra de validade depende do ponto de
entrada (emissão), então é do caso de uso, e o teste de unidade fixa o instante.

**Alternativas.** Calcular `exp` no `JwtTokenEncoder`: a regra de negócio iria para a
infraestrutura e o teste exigiria o contexto.

## R5 — Usuário PACIENTE sem cadastro de paciente

**Decisão.** A entidade `Usuario` expõe `identificacaoDePaciente()`, que devolve o
`pacienteId` para PACIENTE, vazio para os outros perfis e lança `DadosInconsistentesException`
(domínio) para PACIENTE sem vínculo. Antes de emitir, `Usuario.conferirCadastroDoPerfil()` estende a
mesma regra aos três perfis (FR-013: o cadastro vinculado é do tipo do perfil), e o
`EmitirTokenUseCase` a chama. O `ProblemDetailAdvice` traduz em **500**, tipo
`/problemas/dados-inconsistentes`, sem detalhe interno.

*Ajuste da implementação (T055):* a primeira versão conferia só o PACIENTE sem paciente; a
análise de consistência mostrou que um MEDICO vinculado a um paciente receberia token, contra a
FR-013, e a conferência passou a valer para os três perfis.

**Motivo.** É invariante do usuário, então mora na entidade. É defeito de dado do servidor, não
do pedido: 4xx diria ao cliente que ele pode corrigir algo. O banco não consegue garantir essa
coerência (`docs/db/README.md`, "O que o DBML não consegue dizer").

**Alternativas.** 409 ou 422: sugerem erro do cliente. Trigger no banco: recusado no modelo de
dados.

## R6 — Contrato do `POST /api/v1/auth/token`

**Decisão.** Sucesso `200` com
`{ "token": "<jwt>", "tipo": "Bearer", "expiraEm": "2026-12-19T15:00:00Z" }` e
`Cache-Control: no-store`. Falha de credencial (senha errada, usuário inexistente, cabeçalho
ausente ou malformado): **uma única resposta** `401` com `WWW-Authenticate: Basic
realm="agendamento"` e o mesmo `ProblemDetail`. Contrato completo em
[contracts/auth-token.openapi.yaml](contracts/auth-token.openapi.yaml).

**Motivo.** Campos em português como o resto da API (`pacienteId`, `dataHora`). `no-store`
segue a prática de respostas com credencial. A resposta única é a FR-009 e o CA4.

**Alternativas.** Nomes do OAuth 2 (`access_token`, `token_type`, `expires_in`): este endpoint
não é um servidor OAuth 2, e o ADR-007 recusou um.

## R7 — Erros de segurança em `ProblemDetail`

**Decisão.** Os erros que o Spring Security produz antes do controller também saem em
`ProblemDetail` (RFC 9457): `ProblemDetailAuthenticationEntryPoint` (401, com o
`WWW-Authenticate` de cada cadeia: `Basic` no token, `Bearer` no resto) e
`ProblemDetailAccessDeniedHandler` (403). Os demais erros REST passam pelo
`ProblemDetailAdvice` (`@RestControllerAdvice`). O histórico tem os seus equivalentes no pacote
`security`, para as respostas HTTP antes do GraphQL.

**Motivo.** Constituição, Princípio VI: nunca rastro de pilha, sempre `ProblemDetail`. Os
handlers padrão do Spring devolvem corpo vazio.

## R8 — Duas cadeias de filtros

**Decisão.** `SecurityConfig` (agendamento) declara:

1. `@Order(1)`, `securityMatcher("/api/v1/auth/token")`: `httpBasic`, só `POST`, sem sessão,
   sem CSRF, autenticação obrigatória.
2. `@Order(2)`, o resto: `oauth2ResourceServer(jwt)` com o `JwtDecoder` do R3 e o conversor de
   authorities do R9, sem sessão, sem CSRF, `anyRequest().authenticated()` depois das rotas
   públicas do perfil local (R10).

`@EnableMethodSecurity` liga o `@PreAuthorize` dos `*RestController`.

**Motivo.** ADR-007: a senha só aparece numa rota; todas as outras são *stateless*.

## R9 — Prefixo `ROLE_`

**Decisão.** O banco guarda `ROLE_MEDICO`; o domínio usa `Perfil.MEDICO`; o claim `roles` leva
`["MEDICO"]`; o conversor de authorities das cadeias JWT (agendamento e histórico) lê `roles` e
recoloca `ROLE_`. A tradução banco ↔ domínio fica no `UsuarioGateway`; a tradução domínio →
claim, no `TokenGateway`.

**Motivo.** ADR-007 e ADR-013. É o detalhe que o modelo de dados marca como "bug silencioso de
autorização": por isso tem teste de unidade dos dois lados.

## R10 — Rotas públicas só no perfil `local`

**Decisão.** A lista de rotas públicas vem da propriedade `hospital.seguranca.rotas-publicas`,
vazia no `application.yml` e preenchida em `application-local.yml` com
`/actuator/health`, `/actuator/info`, `/actuator/prometheus` e as do Swagger UI (agendamento)
ou do GraphiQL (histórico). `springdoc` e GraphiQL também só ligam no perfil `local`. O
compose roda os serviços com `SPRING_PROFILES_ACTIVE=local`.

**Motivo.** Constituição, Princípio III, e o pedido do P7. Fora do perfil local, tudo exige
token, inclusive o Actuator.

**Alternativa.** `/actuator/health` sempre público: útil para orquestrador, mas nenhum está no
escopo, e a constituição limita a liberação ao perfil local.

## R11 — CA11 a CA13 antes de F2 e F3

**Decisão.** A matriz de permissões vira código nesta sprint: `Permissoes`, em
`infrastructure.api.rest.spring.security`, com uma expressão por linha do agendamento
(`AGENDAR = "hasAnyRole('MEDICO','ENFERMEIRO')"`, `REGISTRAR_ATENDIMENTO = "hasRole('MEDICO')"`,
e as demais). Os testes `F1_CA11` a `F1_CA13` provam a **regra**: um bean de teste anotado com
`@PreAuthorize(Permissoes.AGENDAR)` e `@PreAuthorize(Permissoes.REGISTRAR_ATENDIMENTO)`,
num contexto mínimo com `@EnableMethodSecurity`, chamado com cada perfil, e o
`ProblemDetailAccessDeniedHandler` provado à parte (403, não 401). Nas Sprints 2 e 3, os
`*RestController` de F2 e F3 usam as mesmas constantes, e os testes de ponta a ponta das
linhas da matriz entram com os endpoints (F2 e F3 já os pedem).

**Motivo.** Princípio II: critério sem teste bloqueia a sprint. Princípio I: o endpoint de F2
não pode nascer antes do plano de F2. O alvo de teste fica em `src/test`, então não é
endpoint inventado. A spec diz que a decisão de autorização pertence à F1: é ela que vira
código agora.

**Alternativas.** Deixar CA11–CA13 sem teste até a Sprint 2: bloquearia o fechamento da
Sprint 1. Criar `POST /api/v1/consultas` vazio: viola o Princípio I.

## R12 — O que o histórico protege antes da F5

**Decisão.** O histórico ainda não tem schema GraphQL; sem schema, o Spring for GraphQL não
registra `/graphql`. A cadeia protege `anyRequest()`. Os testes de CA7 a CA10 do histórico
chamam `POST /graphql`, a rota que a F5 vai ocupar: sem token, `401`; com token válido, a
requisição passa do filtro (o teste afirma "não 401 nem 403", hoje `404`). CA10 também confere
que o contexto do histórico não tem `UserDetailsService`, e uma regra ArchUnit nova proíbe o
pacote de usuários do Spring Security no histórico.

**Motivo.** Prova a verificação sem antecipar a F5. A autenticação acontece no filtro, antes
de existir o handler.

## R13 — Escopo de domínio da F1

**Decisão.** Entram no domínio só `Usuario` e `Perfil`. `Paciente`, `Medico`, `Enfermeiro` e os
objetos de valor `Cpf`, `Crm`, `Coren`, `Email` entram com a F2, que é a primeira a precisar
deles. As **tabelas** de pessoa e a carga de demonstração entram já na `V1` (o modelo v1 é um
só e o `CHECK` de usuário aponta para elas).

**Motivo.** Princípio I: código de produção só para o que a spec em execução usa. A emissão
precisa do usuário, do perfil e do `pacienteId`, não do nome nem do CPF.

## R14 — Carga de demonstração

**Decisão.** Três usuários, um por perfil, com identificadores fixos para a collection e os
testes, e senhas documentadas no README (FR-010):

| Login | Senha de demonstração | Perfil | Cadastro |
| --- | --- | --- | --- |
| `dr.house` | `Senha@Medico1` | MEDICO | médico Gregory House, Clínica médica |
| `enf.ana` | `Senha@Enfermeira1` | ENFERMEIRO | enfermeira Ana Lima |
| `paciente.maria` | `Senha@Paciente1` | PACIENTE | paciente Maria Souza |

O hash BCrypt (custo 10, prefixo `$2a$`) é gerado uma vez com o próprio
`BCryptPasswordEncoder` e entra na `V1`; a senha em texto só existe no README e nas requisições
de teste, nunca persistida (Princípio III). Todas têm menos de 72 bytes. Valores fixos em
[data-model.md](data-model.md#carga-de-demonstração).

**Leitura de "nenhuma senha em texto puro".** A FR-010 manda documentar as senhas de
demonstração no README; a F1 SC-003, o Princípio III e a F6 FR-013 proíbem senha em texto puro
**armazenada**: na migração, no banco, em fixture. As três se conciliam assim: senha de
demonstração é pública por definição (só abre o ambiente local) e aparece apenas como dado de
entrada (README, quickstart, requisição de teste); o que se grava é sempre o hash. A SC-003 é
verificada sobre o que se grava: todo `senha_hash` da `V1` e do banco começa com `$2a$` ou `$2b$`.

## R15 — Imagens e compose

**Decisão.** Um `Dockerfile` na raiz, multi-estágio: `build` com `eclipse-temurin:21-jdk`
rodando `./mvnw -B -ntp -pl <módulo> -am package -DskipTests`, e um alvo por serviço
(`agendamento`, `historico`, `notificacao`) sobre `eclipse-temurin:21-jre`, com usuário não
root. No compose, cada serviço tem o seu bloco, `build.target`, variáveis de banco e broker
pelos nomes da rede interna, `SPRING_PROFILES_ACTIVE=local`, `depends_on` com
`service_healthy` da sua infraestrutura e a chave por volume somente leitura: privada só no
agendamento, pública só no histórico. Sem `healthcheck` nos serviços nesta sprint: a imagem JRE
não traz cliente HTTP, e o ensaio confere `/actuator/health` pela máquina.

**Motivo.** Roadmap, Sprint 1, e Princípio VII. O notificações sobe só com o esqueleto: sem
Mongock ativo (Sprint 3) e sem listener.

## R16 — Teste do token emitido pelo agendamento no histórico (CA10)

**Decisão.** Três camadas de prova, sem módulo compartilhado (Princípio IV proíbe JAR comum):
o agendamento testa o conteúdo dos claims; o histórico testa a aceitação de um token com os
mesmos claims, assinado no teste com um par gerado na hora; e o quickstart prova o caminho real
(token de `8081` aceito em `8083`) no compose.

## R17 — Regras ArchUnit novas

**Decisão.** Três regras, que nascem com as classes que vigiam:

| Módulo | Regra | Por quê |
| --- | --- | --- |
| agendamento | `pre_authorize_so_nos_rest_controllers`: método com `@PreAuthorize` só em classe `*RestController` | Princípio III: autorização na borda, nunca no núcleo |
| agendamento | `user_details_service_so_na_seguranca_da_api`: implementação de `UserDetailsService` só em `..infrastructure.api.rest.spring.security..` | ADR-007: a leitura de credencial passa pela porta, não pelo repositório |
| histórico | `historico_nao_conhece_usuarios`: nenhuma classe depende de `org.springframework.security.core.userdetails..`, `..provisioning..` nem `..crypto.password..` | F1 FR-011 e CA10: o histórico só verifica |

Total: 30 no agendamento, 15 no histórico, 12 nas notificações (57). Os números entram no
README, no roadmap e nos DAS no commit que cria as regras.

## R18 — Decisões que exigiriam ADR novo

Nenhuma. Cada decisão acima detalha um ADR existente sem mudá-lo: R1, R3, R8 e R9 detalham o
ADR-007; R2 e R13 aplicam o ADR-002 (a porta `IPasswordEncoder` continua no catálogo, só não
nasce sem um caso de uso que a use); R14 segue o ADR-013; R10 é o Princípio III. Se a
implementação precisar mudar o formato do token, o algoritmo ou o lugar da autorização, aí sim
cabe um ADR que substitua o ADR-007.
