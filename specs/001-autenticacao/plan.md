# Implementation Plan: F1 — Autenticação e perfis de acesso

**Branch**: `feature/sprint-1-plano-da-f1` (feature `001-autenticacao`) | **Date**: 2026-12-19 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/001-autenticacao/spec.md` · Prompt: P7 de
[`docs/sdd/prompts-spec-kit.md`](../../docs/sdd/prompts-spec-kit.md#p7--f1-autenticação-plano)

**Sprint**: 1 · **Constituição**: 2.0.0 · **ADRs**: 002, 003, 004, 007, 011, 013

## Summary

O agendamento passa a emitir um JWT RS256 em `POST /api/v1/auth/token`, trocando usuário e
senha (HTTP Basic) por um token de 1 hora com `sub`, `uid`, `roles`, `pacienteId` (só PACIENTE),
`iss` e `exp`. A emissão percorre os quatro anéis da Arquitetura Limpa: o `UserDetailsService`
da infraestrutura chega ao núcleo pela porta `ICredencialReader`, e o token é codificado pelo
Nimbus atrás de `ITokenEncoder`. O histórico verifica o mesmo token só com a chave pública, sem
cadastro de usuários. A matriz de permissões vira código (`Permissoes`), provada já nesta
sprint e aplicada nos endpoints de F2 e F3. A sprint também entrega o `Dockerfile` com um alvo
por serviço, os três serviços no compose e um teste de contexto por serviço. As decisões estão
em [research.md](research.md).

## Technical Context

**Language/Version**: Java 21 (LTS)

**Primary Dependencies**: Spring Boot 4.2.0 (Web MVC, Validation, Data JPA, Flyway, Actuator),
Spring Security 7 com OAuth2 Resource Server e `spring-security-oauth2-jose` (Nimbus),
springdoc-openapi 3.3.0. Todas já declaradas nos `pom.xml` da Sprint 0; nenhuma dependência nova.

**Storage**: PostgreSQL 16, banco `agendamento` (Flyway `V1__identidade_e_cadastros.sql`). O
histórico não cria tabela nesta sprint.

**Testing**: JUnit 5, AssertJ, Mockito, `spring-security-test`, MockMvc, Testcontainers
PostgreSQL e MongoDB, ArchUnit 1.4.1.

**Target Platform**: contêiner Linux (`eclipse-temurin:21-jre`) no Docker Compose.

**Project Type**: três serviços web em Maven multi-módulo (`agendamento-service`,
`historico-service`, `notificacao-service`).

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
| III. Segurança por padrão | Tudo autenticado; rotas públicas só no perfil `local` (R10); BCrypt; RS256; chave por volume; autorização só nos `*RestController` (regra ArchUnit nova); `pacienteId` só do token. | ✅ |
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
Dockerfile                                         # novo: build + alvos agendamento, historico, notificacao
.dockerignore                                      # novo: target/, certs/, .git/ fora do contexto de build
docker-compose.yml                                 # + blocos agendamento, historico, notificacao
.env.example                                       # + JWT_PRIVATE_KEY_FILE, JWT_PUBLIC_KEY_FILE (caminhos na máquina, não chaves)

agendamento-service/src/main/java/br/com/fiap/hospital/agendamento/
├── domain/
│   ├── entity/usuario/        Usuario, Perfil
│   └── exception/             DadosInconsistentesException
├── application/
│   ├── gateway/               IUsuarioGateway, ITokenGateway
│   ├── usecase/auth/          CarregarCredencialUseCase, EmitirTokenUseCase
│   └── dto/                   CredencialDTO, TokenEmitidoDTO
├── adapter/
│   ├── controller/            AuthController
│   ├── gateway/               UsuarioGateway, TokenGateway
│   ├── datasource/            IUsuarioDataSource
│   ├── datasource/data/       UsuarioData
│   ├── service/               ITokenEncoder
│   ├── service/data/          TokenData
│   ├── presenter/             AuthPresenter
│   └── presenter/view/        CredencialView, TokenView
└── infrastructure/
    ├── main/                  CompositionConfig (+ Clock, AuthController, ICredencialReader)
    ├── api/rest/spring/       ProblemDetailAdvice, OpenApiConfig
    ├── api/rest/spring/auth/  AuthRestController, TokenResponse
    ├── api/rest/spring/security/
    │                          SecurityConfig, SegurancaProperties, ICredencialReader,
    │                          CredencialUserDetailsService, RolesClaimAuthoritiesConverter,
    │                          ProblemDetailAuthenticationEntryPoint,
    │                          ProblemDetailAccessDeniedHandler, Permissoes
    ├── persistence/jpa/usuario/
    │                          UsuarioJpaEntity, PerfilJpaEntity, UsuarioJpaRepository,
    │                          UsuarioDataSourceJpa
    ├── token/jwt/             ChavesRsa, JwtKeyConfig, JwtTokenEncoder
    └── crypto/                PasswordEncoderConfig
agendamento-service/src/main/resources/
├── application.yml                    # + hospital.jwt.*, hospital.seguranca.*, problemdetails
├── application-local.yml              # novo: rotas públicas, springdoc ligado
└── db/migration/V1__identidade_e_cadastros.sql

historico-service/src/main/java/br/com/fiap/hospital/historico/security/
                               SecurityConfig, RolesClaimAuthoritiesConverter,
                               ProblemDetailAuthenticationEntryPoint,
                               ProblemDetailAccessDeniedHandler
historico-service/src/main/resources/
├── application.yml                    # + hospital.jwt.chave-publica, hospital.seguranca.*
└── application-local.yml              # novo: rotas públicas, GraphiQL ligado

notificacao-service/src/main/resources/application-local.yml   # novo: só o perfil do compose
```

**Structure Decision**: os três módulos Maven da Sprint 0, cada um na arquitetura do seu ADR.
Nenhum módulo, pacote raiz ou dependência novos. O notificações só ganha o bloco no compose e o
alvo no `Dockerfile`.

## Classes por serviço e camada

As classes de `domain`, `application` e `adapter` do agendamento, com assinatura e invariantes,
estão em [data-model.md](data-model.md#classes-do-agendamento-por-camada). Aqui, as de
infraestrutura e as do histórico, que são onde a segurança do Spring mora.

### agendamento-service · infrastructure

| Classe | Pacote | Responsabilidade | Depende de |
| --- | --- | --- | --- |
| `CompositionConfig` | `main` | `@Bean Clock` (UTC), `@Bean AuthController`, `@Bean ICredencialReader` (`authController::credencialDe`) | adapter, api, persistence, token |
| `SecurityConfig` | `api.rest.spring.security` | Duas cadeias (R8); `@EnableMethodSecurity`; sem sessão; CSRF desligado | `PasswordEncoder`, `JwtDecoder` por tipo |
| `SegurancaProperties` | idem | `hospital.seguranca.rotas-publicas` (R10) | — |
| `ICredencialReader` | idem | interface funcional `Optional<CredencialView> credencialDe(String login)` (R1) | adapter (view) |
| `CredencialUserDetailsService` | idem | `UserDetailsService` que só chama `ICredencialReader` | — |
| `RolesClaimAuthoritiesConverter` | idem | claim `roles` → `ROLE_*` (R9) | — |
| `ProblemDetailAuthenticationEntryPoint` | idem | 401 `ProblemDetail` + `WWW-Authenticate` (Basic ou Bearer, por cadeia) | — |
| `ProblemDetailAccessDeniedHandler` | idem | 403 `ProblemDetail` | — |
| `RespostaDeProblema` | idem | monta o `ProblemDetail` e o escreve na resposta, para os dois handlers | — |
| `Permissoes` | idem | uma expressão `@PreAuthorize` por linha da matriz do agendamento (R11) | — |
| `AuthRestController` | `api.rest.spring.auth` | `POST /api/v1/auth/token`: lê o login autenticado, chama `AuthController.emitir`, `Cache-Control: no-store` | adapter |
| `TokenResponse` | idem | `record (token, tipo, expiraEm)` — o contrato HTTP | — |
| `ProblemDetailAdvice` | `api.rest.spring` | `DadosInconsistentesException` → 500; base para F2 e F3 | domain (exceções) |
| `OpenApiConfig` | `api.rest.spring` | esquemas `basic` e `bearer` no springdoc | — |
| `JpaConfig` | `persistence.jpa` | `@EnableJpaRepositories` e `@EntityScan` no pacote: a classe de aplicação fica em `main`, e a varredura automática só olharia ali | — |
| `UsuarioJpaEntity`, `PerfilJpaEntity` | `persistence.jpa.usuario` | mapeamento de `usuario`, `perfil`, `usuario_perfil` | — |
| `UsuarioJpaRepository` | idem | `@Query` com `JOIN FETCH` do perfil, por login | — |
| `UsuarioDataSourceJpa` | idem | `IUsuarioDataSource` sobre o repositório | adapter |
| `ChavesRsa` | `token.jwt` | lê PKCS#8, deriva a pública, falha com mensagem clara se faltar | — |
| `JwtKeyConfig` | idem | beans `JwtEncoder` e `JwtDecoder` (assinatura, `exp`, `iss`) | `ChavesRsa` |
| `JwtTokenEncoder` | idem | `ITokenEncoder`: `TokenData` → JWT RS256 | adapter |
| `PasswordEncoderConfig` | `crypto` | `BCryptPasswordEncoder(10)` (R2) | — |

Confere com as regras atuais: `api` não importa `main`, `persistence`, `token` nem `crypto`
(recebe beans pelo tipo do Spring); Nimbus só em `token`; JPA só em `persistence`; Spring
Security só em `api`, `token`, `crypto` e `main`.

### historico-service · security

| Classe | Responsabilidade |
| --- | --- |
| `SecurityConfig` | Uma cadeia, Resource Server, `JwtDecoder` com a chave pública (`hospital.jwt.chave-publica`) e validação de `exp` e `iss`; rotas públicas só no perfil `local`; `anyRequest().authenticated()` |
| `ChavePublicaRsa` | lê a pública X.509 e impede o serviço de subir se ela faltar ou for inválida |
| `SegurancaProperties`, `RespostaDeProblema` | rotas públicas e escrita do `ProblemDetail`, como no agendamento |
| `RolesClaimAuthoritiesConverter` | claim `roles` → `ROLE_*` (duplicado do agendamento de propósito: Princípio IV) |
| `ProblemDetailAuthenticationEntryPoint`, `ProblemDetailAccessDeniedHandler` | 401 e 403 em `ProblemDetail` antes do GraphQL |

As camadas `controller`, `service` e `repository` continuam vazias: entram com a F5.

### notificacao-service

Nenhuma classe nova. Entra no compose com o esqueleto da Sprint 0.

## Migrações

| Banco | Arquivo | Conteúdo |
| --- | --- | --- |
| `agendamento` | `V1__identidade_e_cadastros.sql` | As seis tabelas do modelo v1, as restrições e a carga de demonstração ([data-model.md](data-model.md#banco-do-agendamento)) |
| `historico` | — | Nenhuma (Sprint 4) |
| `notificacao` | — | Nenhuma (Mongock na Sprint 3) |

## Contrato

- `POST /api/v1/auth/token`: [contracts/auth-token.openapi.yaml](contracts/auth-token.openapi.yaml)
  — `200` com `{ token, tipo, expiraEm }`; resposta única `401` para senha errada e usuário
  inexistente (FR-009); `500` para PACIENTE sem cadastro.
- Claims, verificação e respostas 401 e 403 dos dois serviços:
  [contracts/jwt-claims.md](contracts/jwt-claims.md).

## Requisitos → onde são atendidos

| FR | Onde |
| --- | --- |
| FR-001 perfil único | `uk_usuario_perfil_usuario` na `V1`; `Usuario` com um `Perfil` |
| FR-002 BCrypt | `PasswordEncoderConfig`; hashes da `V1`; teste da SC-003 |
| FR-003 troca de credenciais | cadeia Basic + `AuthRestController` |
| FR-004 claims e 1 h | `EmitirTokenUseCase` (validade) + `TokenGateway` (claims) |
| FR-005 `pacienteId` só para PACIENTE | `Usuario.identificacaoDePaciente()` + `TokenGateway` |
| FR-006 RSA, chave por volume | `ChavesRsa`, `JwtKeyConfig`; volumes no compose |
| FR-007 recusa sem token válido | cadeias JWT dos dois serviços + `ProblemDetailAuthenticationEntryPoint` |
| FR-008 matriz | `Permissoes` + `@PreAuthorize` nos `*RestController` (F2, F3) + regra ArchUnit |
| FR-009 resposta única | `DaoAuthenticationProvider` + entry point da cadeia Basic |
| FR-010 demonstração | carga da `V1`; senhas no README |
| FR-011 histórico só verifica | `security.SecurityConfig` do histórico + regra `historico_nao_conhece_usuarios` |
| FR-012 `pacienteId` só do token | garantido aqui pelo claim; aplicado no `HistoricoService` da F5 (constituição, Princípio III) |
| FR-013 um cadastro por usuário, do tipo do perfil | `ck_usuario_uma_pessoa` e únicos de vínculo no banco; `Usuario.conferirCadastroDoPerfil()` antes de emitir |
| FR-014 `uid` = autoria | `uid` = `usuario.id`, o mesmo que F2 e F3 gravam em `registrado_por_usuario_id` |

## Configuração e ambiente

| Propriedade | Agendamento | Histórico | Padrão local (fora do compose) |
| --- | --- | --- | --- |
| `hospital.jwt.chave-privada` | ✔ (`JWT_PRIVATE_KEY`) | — | `file:../certs/private.pem` |
| `hospital.jwt.chave-publica` | — | ✔ (`JWT_PUBLIC_KEY`) | `file:../certs/public.pem` |
| `hospital.seguranca.rotas-publicas` | ✔ | ✔ | vazio; preenchido em `application-local.yml` |
| `spring.mvc.problemdetails.enabled` | `true` | `true` | — |
| `springdoc.api-docs.enabled`, `springdoc.swagger-ui.enabled` | `false`; `true` no `local` | — | — |
| `spring.graphql.graphiql.enabled` | — | `false`; `true` no `local` | — |

Compose (R15): blocos `agendamento` (8081), `notificacao` (8082) e `historico` (8083), cada um
com `build.target`, `SPRING_PROFILES_ACTIVE=local`, endereços da rede interna (`db-*`,
`kafka:29092`, `rabbitmq`, `mailpit`) e `depends_on` com `service_healthy`. Volumes de chave,
somente leitura: `./certs/private.pem` só no agendamento, `./certs/public.pem` só no histórico.

## Regras ArchUnit

As 54 regras da Sprint 0 continuam como estão (28 no agendamento, 14 no histórico, 12 nas
notificações), e passam a ter classes de verdade para vigiar. Entram três (R17):

| Módulo | Classe de teste | Regra nova |
| --- | --- | --- |
| agendamento | `InfrastructureModulesTest` | `pre_authorize_so_nos_rest_controllers` |
| agendamento | `InfrastructureModulesTest` | `user_details_service_so_na_seguranca_da_api` |
| histórico | `ArchitectureTest` | `historico_nao_conhece_usuarios` |

Total depois da sprint: **57** (30 + 15 + 12).

## Estratégia de teste

| Nível | Onde | Ferramentas | O que prova |
| --- | --- | --- | --- |
| Unidade, sem Spring | `domain`, `application`, `adapter` | JUnit, AssertJ, dublês escritos à mão (lambdas das portas), `Clock.fixed` | Invariantes do `Usuario`, validade de 1 h, claims por perfil, tradução `ROLE_` |
| Regra de autorização | `infrastructure.api...security` | contexto mínimo com `@EnableMethodSecurity` e um alvo de teste anotado | Matriz do agendamento (CA11–CA13) |
| Integração HTTP | `agendamento`, `historico` | `@SpringBootTest` em porta aleatória com o `HttpClient` do JDK (a cadeia de filtros inteira), Testcontainers PostgreSQL, par RSA gerado no teste | Emissão, recusas, respostas em `ProblemDetail` |
| Banco | `agendamento` | Testcontainers PostgreSQL + Flyway | `V1`, restrições, hashes |
| Contexto | os três | `@SpringBootTest` com Testcontainers | Cada serviço sobe; o agendamento e o histórico não sobem sem chave |
| Arquitetura | os três | ArchUnit | 57 regras |

Os testes de integração geram um par RSA temporário e o passam por `@DynamicPropertySource`:
nenhuma chave fica em `src/test`. Senhas de demonstração aparecem só como entrada das
requisições de teste (research R14).

### Um teste por critério

| Critério | Teste | Classe de teste (camada) |
| --- | --- | --- |
| CA1 | `F1_CA1_medicoRecebeTokenComPerfilUidEValidadeDeUmaHora` | `AuthTokenIT` (infra, HTTP); e `F1_CA1_validadeDoTokenEDeUmaHora` em `EmitirTokenUseCaseTest` (application) |
| CA2 | `F1_CA2_enfermeiroRecebeTokenComPerfilEnfermeiro` | `AuthTokenIT` |
| CA3 | `F1_CA3_senhaErradaRecebe401SemToken` | `AuthTokenIT` |
| CA4 | `F1_CA4_usuarioInexistenteRecebeAMesmaRespostaDaSenhaErrada` | `AuthTokenIT` (compara status, cabeçalhos e corpo) |
| CA5 | `F1_CA5_pacienteRecebeTokenComPacienteId` | `AuthTokenIT`; e `F1_CA5_tokenDoPacienteTrazPacienteId` em `TokenGatewayTest` (adapter) |
| CA6 | `F1_CA6_medicoRecebeTokenSemPacienteId` | `AuthTokenIT`; e `F1_CA6_tokenDoMedicoNaoTrazPacienteId` em `TokenGatewayTest` |
| CA7 | `F1_CA7_semTokenRecebe401` | `ProtecaoDasRotasIT` (agendamento) e `VerificacaoDoTokenIT` (histórico) |
| CA8 | `F1_CA8_tokenExpiradoRecebe401` | idem |
| CA9 | `F1_CA9_tokenAdulteradoOuDeOutraChaveRecebe401` | idem |
| CA10 | `F1_CA10_historicoAceitaTokenValidoSemCadastroDeUsuarios` | `VerificacaoDoTokenIT` + regra `historico_nao_conhece_usuarios` |
| CA11 | `F1_CA11_pacienteNaoPodeAgendar` | `PermissoesTest` (regra) + `ProblemDetailAccessDeniedHandlerTest` (403, não 401) |
| CA12 | `F1_CA12_enfermeiroNaoPodeRegistrarAtendimento` | `PermissoesTest` |
| CA13 | `F1_CA13_medicoPodeRegistrarAtendimento` | `PermissoesTest` |
| CA14 | `F1_CA14_bancoRecusaSegundoPerfilParaOMesmoUsuario` | `PerfilUnicoIT` (persistência) |

Além dos critérios, sem código de CA: usuário com cadastro de outro tipo que o do perfil (o
PACIENTE sem paciente, o MEDICO ligado a um paciente) gera 500 `dados-inconsistentes`; senha acima de 72 bytes é recusada pelo codificador; todo `senha_hash`
começa com `$2a$` ou `$2b$` (SC-003); `ck_usuario_uma_pessoa` e os únicos de vínculo recusam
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
