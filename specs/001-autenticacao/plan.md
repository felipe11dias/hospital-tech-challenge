# Implementation Plan: F1 — Autenticação e perfis de acesso

**Branch**: `feature/sprint-1-plano-da-f1` (feature `001-autenticacao`) | **Date**: 2026-12-19 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/001-autenticacao/spec.md` · Prompt: P7 de
[`docs/sdd/prompts-spec-kit.md`](../../docs/sdd/prompts-spec-kit.md#p7--f1-autenticação-plano)

**Sprint**: 1 · **Constituição**: 2.0.0 · **ADRs**: 002, 003, 004, 007, 011, 013

## Summary

O agendamento passa a emitir um JWT RS256 em `POST /api/v1/auth/token`, trocando usuário e
senha (HTTP Basic) por um token de 1 hora com `sub`, `uid`, `roles`, `patientId` (só PATIENT),
`iss` e `exp`. A emissão percorre os quatro anéis da Arquitetura Limpa: o `UserDetailsService`
da infraestrutura chega ao núcleo pela porta `ICredentialReader`, e o token é codificado pelo
Nimbus atrás de `ITokenEncoder`. O histórico verifica o mesmo token só com a chave pública, sem
cadastro de usuários. A matriz de permissões vira código (`Permissions`), provada já nesta
sprint e aplicada nos endpoints de F2 e F3. A sprint também entrega o `Dockerfile` com um alvo
por serviço, os três serviços no compose e um teste de contexto por serviço. As decisões estão
em [research.md](research.md).

## Technical Context

**Language/Version**: Java 21 (LTS)

**Primary Dependencies**: Spring Boot 4.2.0 (Web MVC, Validation, Data JPA, Flyway, Actuator),
Spring Security 7 com OAuth2 Resource Server e `spring-security-oauth2-jose` (Nimbus),
springdoc-openapi 3.3.0. Todas já declaradas nos `pom.xml` da Sprint 0; nenhuma dependência nova.

**Storage**: PostgreSQL 16, banco `scheduling` (Flyway `V1__identity_and_people.sql`). O
histórico não cria tabela nesta sprint.

**Testing**: JUnit 5, AssertJ, Mockito, `spring-security-test`, MockMvc, Testcontainers
PostgreSQL e MongoDB, ArchUnit 1.4.1.

**Target Platform**: contêiner Linux (`eclipse-temurin:21-jre`) no Docker Compose.

**Project Type**: três serviços web em Maven multi-módulo (`scheduling-service`,
`history-service`, `notification-service`).

**Performance Goals**: nenhuma meta numérica na spec. O custo dominante da emissão é a
comparação BCrypt de custo 10, da ordem de décimos de segundo, aceito pela SC-001 (token em
menos de 2 minutos seguindo o README). Tempo de resposta alvo: a definir com stakeholders.

**Constraints**: chave privada só por volume, nunca no repositório; o serviço não sobe sem a
sua chave; nada de sessão no servidor; respostas de erro em `ProblemDetail`; as regras ArchUnit
existentes não são afrouxadas.

**Scale/Scope**: três usuários de demonstração, três perfis; seis tabelas no banco do
agendamento; uma operação REST; uma cadeia de verificação no histórico.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio | Como o plano cumpre | Situação |
| --- | --- | --- |
| I. Spec-First | Só o que F1 pede. Pessoas e objetos de valor no domínio ficam para a F2 (research R13); nenhum endpoint de consulta nasce aqui (R11, R12). `plan.md` e `tasks.md` versionados antes do primeiro commit de código. | ✅ |
| II. Critério → Teste | CA1–CA14 têm teste `F1_CA<m>_...` nesta sprint, inclusive CA11–CA13, provados sobre a regra de autorização (R11). Tabela em [Estratégia de teste](#estratégia-de-teste). | ✅ |
| III. Segurança por padrão | Tudo autenticado; rotas públicas só no perfil `local` (R10); BCrypt; RS256; chave por volume; autorização só nos `*RestController` (regra ArchUnit nova); `patientId` só do token. | ✅ |
| IV. Autonomia | O histórico não lê banco do agendamento nem cadastro de usuários (FR-011); o contrato do token é duplicado em cada serviço, sem JAR comum (R16). | ✅ |
| V. Mensageria confiável | Não se aplica: a F1 não publica nem consome evento. | — |
| VI. Arquitetura verificada | Cada classe tem serviço e camada ([Classes](#classes-por-serviço-e-camada)); as 54 regras continuam valendo e entram 3 novas (R17). | ✅ |
| VII. Operabilidade | `Dockerfile` e compose com os três serviços; o par RSA é o único passo manual, documentado no README. | ✅ |
| Stack obrigatória | Nenhuma tecnologia fora da tabela; nenhuma versão trocada. | ✅ |

Sem violação: [Complexity Tracking](#complexity-tracking) fica vazio.

## Project Structure

### Documentation (this feature)

```text
specs/001-autenticacao/
├── spec.md
├── plan.md               # este arquivo
├── research.md           # decisões R1–R18
├── data-model.md         # V1, carga de demonstração, classes de cada camada
├── quickstart.md         # validação de ponta a ponta
├── contracts/
│   ├── auth-token.openapi.yaml   # POST /api/v1/auth/token
│   └── jwt-claims.md             # claims, verificação e respostas 401/403
├── checklists/requirements.md
└── tasks.md              # 56 tarefas, T001–T056
```

### Source Code (repository root)

Só arquivos novos ou alterados. Os pacotes e os `package-info` já existem (Sprint 0).

```text
Dockerfile                                         # novo: build + alvos scheduling, history, notification
.dockerignore                                      # novo: target/, certs/, .git/ fora do contexto de build
docker-compose.yml                                 # + blocos scheduling, history, notification
.env.example                                       # + JWT_PRIVATE_KEY_FILE, JWT_PUBLIC_KEY_FILE (caminhos na máquina, não chaves)

scheduling-service/src/main/java/br/com/fiap/hospital/scheduling/
├── domain/
│   ├── Guard                  cláusulas de guarda das invariantes
│   ├── entity/user/           User, Role
│   └── exception/             DomainException, InvariantViolationException, InconsistentDataException
├── application/
│   ├── gateway/               IUserGateway, ITokenGateway
│   ├── usecase/auth/          LoadCredentialUseCase, IssueTokenUseCase
│   └── dto/                   CredentialDTO, IssuedTokenDTO
├── adapter/
│   ├── controller/            AuthController
│   ├── gateway/               UserGateway, TokenGateway
│   ├── datasource/            IUserDataSource
│   ├── datasource/data/       UserData
│   ├── service/               ITokenEncoder
│   ├── service/data/          TokenData
│   ├── presenter/             AuthPresenter
│   └── presenter/view/        CredentialView, TokenView
└── infrastructure/
    ├── main/                  CompositionConfig (+ Clock, AuthController, ICredentialReader)
    ├── api/rest/spring/       ProblemDetailAdvice, OpenApiConfig
    ├── api/rest/spring/auth/  AuthRestController, TokenResponse
    ├── api/rest/spring/security/
    │                          SecurityConfig, HospitalSecurityProperties, ICredentialReader,
    │                          CredentialUserDetailsService, RolesClaimAuthoritiesConverter,
    │                          ProblemDetailAuthenticationEntryPoint,
    │                          ProblemDetailAccessDeniedHandler, Permissions
    ├── persistence/jpa/user/
    │                          UserJpaEntity, RoleJpaEntity, UserJpaRepository,
    │                          UserDataSourceJpa
    ├── token/jwt/             RsaKeys, JwtKeyConfig, JwtTokenEncoder
    └── crypto/                PasswordEncoderConfig
scheduling-service/src/main/resources/
├── application.yml                    # + hospital.jwt.*, hospital.security.*, problemdetails
├── application-local.yml              # novo: rotas públicas, springdoc ligado
└── db/migration/V1__identity_and_people.sql

history-service/src/main/java/br/com/fiap/hospital/history/security/
                               SecurityConfig, RolesClaimAuthoritiesConverter,
                               ProblemDetailAuthenticationEntryPoint,
                               ProblemDetailAccessDeniedHandler
history-service/src/main/resources/
├── application.yml                    # + hospital.jwt.public-key, hospital.security.*
└── application-local.yml              # novo: rotas públicas, GraphiQL ligado

notification-service/src/main/resources/application-local.yml   # novo: só o perfil do compose
```

**Structure Decision**: os três módulos Maven da Sprint 0, cada um na arquitetura do seu ADR.
Nenhum módulo, pacote raiz ou dependência novos. O notificações só ganha o bloco no compose e o
alvo no `Dockerfile`.

## Classes por serviço e camada

As classes de `domain`, `application` e `adapter` do agendamento, com assinatura e invariantes,
estão em [data-model.md](data-model.md#classes-do-agendamento-por-camada). Aqui, as de
infraestrutura e as do histórico, que são onde a segurança do Spring mora.

### scheduling-service · infrastructure

| Classe | Pacote | Responsabilidade | Depende de |
| --- | --- | --- | --- |
| `CompositionConfig` | `main` | `@Bean Clock` (UTC), `@Bean AuthController`, `@Bean ICredentialReader` (`authController::credentialOf`) | adapter, api, persistence, token |
| `SecurityConfig` | `api.rest.spring.security` | Duas cadeias (R8); `@EnableMethodSecurity`; sem sessão; CSRF desligado | `PasswordEncoder`, `JwtDecoder` por tipo |
| `HospitalSecurityProperties` | idem | `hospital.security.public-routes` (R10) | — |
| `ICredentialReader` | idem | interface funcional `Optional<CredentialView> credentialOf(String login)` (R1) | adapter (view) |
| `CredentialUserDetailsService` | idem | `UserDetailsService` que só chama `ICredentialReader` | — |
| `RolesClaimAuthoritiesConverter` | idem | claim `roles` → `ROLE_*` (R9) | — |
| `ProblemDetailAuthenticationEntryPoint` | idem | 401 `ProblemDetail` + `WWW-Authenticate` (Basic ou Bearer, por cadeia) | — |
| `ProblemDetailAccessDeniedHandler` | idem | 403 `ProblemDetail` | — |
| `ProblemResponse` | idem | monta o `ProblemDetail` e o escreve na resposta, para os dois handlers | — |
| `Permissions` | idem | uma expressão `@PreAuthorize` por linha da matriz do agendamento (R11) | — |
| `AuthRestController` | `api.rest.spring.auth` | `POST /api/v1/auth/token`: lê o login autenticado, chama `AuthController.issue`, `Cache-Control: no-store` | adapter |
| `TokenResponse` | idem | `record (token, type, expiresAt)` — o contrato HTTP | — |
| `ProblemDetailAdvice` | `api.rest.spring` | `InconsistentDataException` → 500; base para F2 e F3 | domain (exceções) |
| `OpenApiConfig` | `api.rest.spring` | esquemas `basic` e `bearer` no springdoc | — |
| `JpaConfig` | `persistence.jpa` | `@EnableJpaRepositories` e `@EntityScan` no pacote: a classe de aplicação fica em `main`, e a varredura automática só olharia ali | — |
| `UserJpaEntity`, `RoleJpaEntity` | `persistence.jpa.user` | mapeamento de `user_account`, `role`, `user_role` | — |
| `UserJpaRepository` | idem | `@Query` com `JOIN FETCH` do perfil, por login | — |
| `UserDataSourceJpa` | idem | `IUserDataSource` sobre o repositório | adapter |
| `RsaKeys` | `token.jwt` | lê PKCS#8, deriva a pública, falha com mensagem clara se faltar | — |
| `JwtKeyConfig` | idem | beans `JwtEncoder` e `JwtDecoder` (assinatura, `exp`, `iss`) | `RsaKeys` |
| `JwtTokenEncoder` | idem | `ITokenEncoder`: `TokenData` → JWT RS256 | adapter |
| `PasswordEncoderConfig` | `crypto` | `BCryptPasswordEncoder(10)` (R2) | — |

Confere com as regras atuais: `api` não importa `main`, `persistence`, `token` nem `crypto`
(recebe beans pelo tipo do Spring); Nimbus só em `token`; JPA só em `persistence`; Spring
Security só em `api`, `token`, `crypto` e `main`.

### history-service · security

| Classe | Responsabilidade |
| --- | --- |
| `SecurityConfig` | Uma cadeia, Resource Server, `JwtDecoder` com a chave pública (`hospital.jwt.public-key`) e validação de `exp` e `iss`; rotas públicas só no perfil `local`; `anyRequest().authenticated()` |
| `RsaPublicKeyLoader` | lê a pública X.509 e impede o serviço de subir se ela faltar ou for inválida |
| `HospitalSecurityProperties`, `ProblemResponse` | rotas públicas e escrita do `ProblemDetail`, como no agendamento |
| `RolesClaimAuthoritiesConverter` | claim `roles` → `ROLE_*` (duplicado do agendamento de propósito: Princípio IV) |
| `ProblemDetailAuthenticationEntryPoint`, `ProblemDetailAccessDeniedHandler` | 401 e 403 em `ProblemDetail` antes do GraphQL |

As camadas `controller`, `service` e `repository` continuam vazias: entram com a F5.

### notification-service

Nenhuma classe nova. Entra no compose com o esqueleto da Sprint 0.

## Migrações

| Banco | Arquivo | Conteúdo |
| --- | --- | --- |
| `scheduling` | `V1__identity_and_people.sql` | As seis tabelas do modelo v1, as restrições e a carga de demonstração ([data-model.md](data-model.md#banco-do-agendamento)) |
| `history` | — | Nenhuma (Sprint 4) |
| `notification` | — | Nenhuma (Mongock na Sprint 3) |

## Contrato

- `POST /api/v1/auth/token`: [contracts/auth-token.openapi.yaml](contracts/auth-token.openapi.yaml)
  — `200` com `{ token, type, expiresAt }`; resposta única `401` para senha errada e usuário
  inexistente (FR-009); `500` para PATIENT sem cadastro.
- Claims, verificação e respostas 401 e 403 dos dois serviços:
  [contracts/jwt-claims.md](contracts/jwt-claims.md).

## Requisitos → onde são atendidos

| FR | Onde |
| --- | --- |
| FR-001 perfil único | `uk_user_role_user` na `V1`; `User` com um `Role` |
| FR-002 BCrypt | `PasswordEncoderConfig`; hashes da `V1`; teste da SC-003 |
| FR-003 troca de credenciais | cadeia Basic + `AuthRestController` |
| FR-004 claims e 1 h | `IssueTokenUseCase` (validade) + `TokenGateway` (claims) |
| FR-005 `patientId` só para PATIENT | `User.patientIdentification()` + `TokenGateway` |
| FR-006 RSA, chave por volume | `RsaKeys`, `JwtKeyConfig`; volumes no compose |
| FR-007 recusa sem token válido | cadeias JWT dos dois serviços + `ProblemDetailAuthenticationEntryPoint` |
| FR-008 matriz | `Permissions` + `@PreAuthorize` nos `*RestController` (F2, F3) + regra ArchUnit |
| FR-009 resposta única | `DaoAuthenticationProvider` + entry point da cadeia Basic |
| FR-010 demonstração | carga da `V1`; senhas no README |
| FR-011 histórico só verifica | `security.SecurityConfig` do histórico + regra `history_does_not_know_users` |
| FR-012 `patientId` só do token | garantido aqui pelo claim; aplicado no `HistoryService` da F5 (constituição, Princípio III) |
| FR-013 um cadastro por usuário, do tipo do perfil | `ck_user_account_one_person` e únicos de vínculo no banco; `User.checkPersonMatchesRole()` antes de emitir |
| FR-014 `uid` = autoria | `uid` = `user_account.id`, o mesmo que F2 e F3 gravam em `registered_by_user_id` |

## Configuração e ambiente

| Propriedade | Agendamento | Histórico | Padrão local (fora do compose) |
| --- | --- | --- | --- |
| `hospital.jwt.private-key` | ✔ (`JWT_PRIVATE_KEY`) | — | `file:../certs/private.pem` |
| `hospital.jwt.public-key` | — | ✔ (`JWT_PUBLIC_KEY`) | `file:../certs/public.pem` |
| `hospital.security.public-routes` | ✔ | ✔ | vazio; preenchido em `application-local.yml` |
| `spring.mvc.problemdetails.enabled` | `true` | `true` | — |
| `springdoc.api-docs.enabled`, `springdoc.swagger-ui.enabled` | `false`; `true` no `local` | — | — |
| `spring.graphql.graphiql.enabled` | — | `false`; `true` no `local` | — |

Compose (R15): blocos `scheduling` (8081), `notification` (8082) e `history` (8083), cada um
com `build.target`, `SPRING_PROFILES_ACTIVE=local`, endereços da rede interna (`db-*`,
`kafka:29092`, `rabbitmq`, `mailpit`) e `depends_on` com `service_healthy`. Volumes de chave,
somente leitura: `./certs/private.pem` só no agendamento, `./certs/public.pem` só no histórico.

## Regras ArchUnit

As 54 regras da Sprint 0 continuam como estão (28 no agendamento, 14 no histórico, 12 nas
notificações), e passam a ter classes de verdade para vigiar. Entram três (R17):

| Módulo | Classe de teste | Regra nova |
| --- | --- | --- |
| agendamento | `InfrastructureModulesTest` | `pre_authorize_only_in_rest_controllers` |
| agendamento | `InfrastructureModulesTest` | `user_details_service_only_in_api_security` |
| histórico | `ArchitectureTest` | `history_does_not_know_users` |

Total depois da sprint: **57** (30 + 15 + 12).

## Estratégia de teste

| Nível | Onde | Ferramentas | O que prova |
| --- | --- | --- | --- |
| Unidade, sem Spring | `domain`, `application`, `adapter` | JUnit, AssertJ, dublês escritos à mão (lambdas das portas), `Clock.fixed` | Invariantes do `User`, validade de 1 h, claims por perfil, tradução `ROLE_` |
| Regra de autorização | `infrastructure.api...security` | contexto mínimo com `@EnableMethodSecurity` e um alvo de teste anotado | Matriz do agendamento (CA11–CA13) |
| Integração HTTP | `scheduling`, `history` | `@SpringBootTest` em porta aleatória com o `HttpClient` do JDK (a cadeia de filtros inteira), Testcontainers PostgreSQL, par RSA gerado no teste | Emissão, recusas, respostas em `ProblemDetail` |
| Banco | `scheduling` | Testcontainers PostgreSQL + Flyway | `V1`, restrições, hashes |
| Contexto | os três | `@SpringBootTest` com Testcontainers | Cada serviço sobe; o agendamento e o histórico não sobem sem chave |
| Arquitetura | os três | ArchUnit | 57 regras |

Os testes de integração geram um par RSA temporário e o passam por `@DynamicPropertySource`:
nenhuma chave fica em `src/test`. Senhas de demonstração aparecem só como entrada das
requisições de teste (research R14).

### Um teste por critério

| Critério | Teste | Classe de teste (camada) |
| --- | --- | --- |
| CA1 | `F1_CA1_doctorReceivesTokenWithRoleUidAndOneHourValidity` | `AuthTokenIT` (infra, HTTP); e `F1_CA1_tokenIsValidForOneHour` em `IssueTokenUseCaseTest` (application) |
| CA2 | `F1_CA2_nurseReceivesTokenWithNurseRole` | `AuthTokenIT` |
| CA3 | `F1_CA3_wrongPasswordReceives401WithoutToken` | `AuthTokenIT` |
| CA4 | `F1_CA4_unknownUserReceivesSameResponseAsWrongPassword` | `AuthTokenIT` (compara status, cabeçalhos e corpo) |
| CA5 | `F1_CA5_patientReceivesTokenWithPatientId` | `AuthTokenIT`; e `F1_CA5_patientTokenCarriesPatientId` em `TokenGatewayTest` (adapter) |
| CA6 | `F1_CA6_doctorReceivesTokenWithoutPatientId` | `AuthTokenIT`; e `F1_CA6_doctorTokenHasNoPatientId` em `TokenGatewayTest` |
| CA7 | `F1_CA7_noTokenReceives401` | `RouteProtectionIT` (agendamento) e `TokenVerificationIT` (histórico) |
| CA8 | `F1_CA8_expiredTokenReceives401` | idem |
| CA9 | `F1_CA9_tamperedOrForeignKeyTokenReceives401` | idem |
| CA10 | `F1_CA10_historyAcceptsValidTokenWithoutUserRegistry` | `TokenVerificationIT` + regra `history_does_not_know_users` |
| CA11 | `F1_CA11_patientCannotScheduleAppointment` | `PermissionsTest` (regra) + `ProblemDetailAccessDeniedHandlerTest` (403, não 401) |
| CA12 | `F1_CA12_nurseCannotRecordEncounter` | `PermissionsTest` |
| CA13 | `F1_CA13_doctorCanRecordEncounter` | `PermissionsTest` |
| CA14 | `F1_CA14_databaseRejectsSecondRoleForSameUser` | `SingleRoleIT` (persistência) |

Além dos critérios, sem código de CA: usuário com cadastro de outro tipo que o do perfil (o
PATIENT sem paciente, o DOCTOR ligado a um paciente) gera 500 `inconsistent-data`; senha acima de 72 bytes é recusada pelo codificador; todo `password_hash`
começa com `$2a$` ou `$2b$` (SC-003); `ck_user_account_one_person` e os únicos de vínculo recusam
dados inválidos (FR-013); o agendamento não sobe sem a chave privada e o histórico sem a
pública. As linhas da matriz que dependem de endpoint são repetidas de ponta a ponta nas
Sprints 2 e 3, com os testes de F2 e F3 (SC-002).

## Decisões que exigem ADR

Nenhuma: as decisões de [research.md](research.md#r18--decisões-que-exigiriam-adr-novo)
detalham o ADR-002, o ADR-007 e o ADR-013 sem mudá-los.

## Documentos a atualizar na implementação

No mesmo commit da mudança (definição de pronto, item 3):

- `README.md`: geração do par RSA, usuários e senhas de demonstração, as 57 regras.
- `docs/DAS/DAS-agendamento.md`, `DAS-historico.md`, `DAS-notificacoes.md` e
  `DAS-sistema-distribuido.md`: situação da implementação e contagem de regras; os rótulos de
  situação dos diagramas em `docs/c4`.
- `docs/arquitetura/agendamento-arquitetura-limpa.md` e `historico-camadas.md`: as regras novas.
- `docs/roadmap.md`: checklist da Sprint 1.

## Constitution Check — depois do desenho

Refeito sobre [data-model.md](data-model.md) e [contracts/](contracts/): nenhuma classe fora da
camada do seu serviço; nenhuma regra ArchUnit afrouxada; nenhum segredo no repositório (as
chaves de teste são geradas em memória); nenhuma dependência fora da stack. **Passa.**

## Complexity Tracking

Sem violações a justificar.
