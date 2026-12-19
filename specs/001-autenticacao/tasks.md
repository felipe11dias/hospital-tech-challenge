---

description: "Tarefas da F1 — Autenticação e perfis de acesso (Sprint 1)"
---

# Tasks: F1 — Autenticação e perfis de acesso

**Input**: Design documents from `specs/001-autenticacao/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md),
[data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)

**Tests**: obrigatórios. A constituição (Princípio II) exige um teste `F1_CA<m>_...` por
critério de aceite; cada teste é uma tarefa própria.

**Organization**: uma fase por história de usuário da spec (US1 a US4), depois da preparação e
da fundação.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: pode rodar em paralelo (arquivos diferentes, sem dependência pendente)
- **[Story]**: história de usuário da spec (US1 a US4)
- **Depende de**: tarefas que precisam estar prontas antes
- **CA / teste**: critério de aceite e nome do teste que o prova

Ordem dentro de cada história: código, depois o teste que o prova. Assim cada tarefa vira um
commit com `./mvnw -B -ntp verify` verde (constituição, "um commit por tarefa"; a mensagem cita
o identificador da tarefa).

## Path Conventions

Os três módulos Maven da Sprint 0. Abreviações usadas nas tarefas:

| Abreviação | Caminho |
| --- | --- |
| `AG/` | `agendamento-service/src/main/java/br/com/fiap/hospital/agendamento/` |
| `AGT/` | `agendamento-service/src/test/java/br/com/fiap/hospital/agendamento/` |
| `AGR/` | `agendamento-service/src/main/resources/` |
| `HI/` | `historico-service/src/main/java/br/com/fiap/hospital/historico/` |
| `HIT/` | `historico-service/src/test/java/br/com/fiap/hospital/historico/` |
| `HIR/` | `historico-service/src/main/resources/` |
| `NOT/` | `notificacao-service/src/test/java/br/com/fiap/hospital/notificacao/` |
| `NOR/` | `notificacao-service/src/main/resources/` |

---

## Phase 1: Setup (configuração e ambiente)

**Purpose**: propriedades, perfis e contêineres que todas as histórias usam (research R10, R15)

- [X] T001 [P] Configurar o agendamento: `hospital.jwt.chave-privada: ${JWT_PRIVATE_KEY:file:../certs/private.pem}`, `hospital.seguranca.rotas-publicas: []`, `spring.mvc.problemdetails.enabled: true`, springdoc desligado; criar o perfil `local` com as rotas públicas (Actuator `health`, `info`, `prometheus`, Swagger UI e `/v3/api-docs`) e o springdoc ligado — em `AGR/application.yml` e `AGR/application-local.yml` · Depende de: —
- [X] T002 [P] Configurar o histórico: `hospital.jwt.chave-publica: ${JWT_PUBLIC_KEY:file:../certs/public.pem}`, `hospital.seguranca.rotas-publicas: []`, `spring.mvc.problemdetails.enabled: true`; perfil `local` com as rotas do Actuator e do GraphiQL e `spring.graphql.graphiql.enabled: true` — em `HIR/application.yml` e `HIR/application-local.yml` · Depende de: —
- [X] T003 [P] Criar o perfil `local` das notificações, só com o que o compose precisa — em `NOR/application-local.yml` · Depende de: —
- [X] T004 [P] Acrescentar `JWT_PRIVATE_KEY_FILE` e `JWT_PUBLIC_KEY_FILE`, os caminhos dos arquivos de chave na máquina que o compose monta por volume (nunca o conteúdo); dentro do contêiner, o compose define `JWT_PRIVATE_KEY` e `JWT_PUBLIC_KEY` (T006) — em `.env.example` · Depende de: —
- [X] T005 Criar o build multi-estágio: estágio `build` em `eclipse-temurin:21-jdk` com `./mvnw -B -ntp -pl <módulo> -am package -DskipTests`; alvos `agendamento`, `historico` e `notificacao` em `eclipse-temurin:21-jre`, usuário não root — em `Dockerfile` e `.dockerignore` · Depende de: —
- [X] T006 Acrescentar os blocos `agendamento` (8081), `notificacao` (8082) e `historico` (8083): `build.target`, `SPRING_PROFILES_ACTIVE=local`, endereços da rede interna, `depends_on` com `service_healthy`; volume somente leitura `./certs/private.pem` só no agendamento e `./certs/public.pem` só no histórico; atualizar o cabeçalho do arquivo — em `docker-compose.yml` · Depende de: T001, T002, T003, T005

---

## Phase 2: Foundational (pré-requisitos de todas as histórias)

**Purpose**: banco, domínio mínimo, chaves, criptografia e a cadeia JWT do agendamento

**⚠️ CRITICAL**: nenhuma história começa antes desta fase

- [X] T007 Escrever a migração do modelo v1 sem redesenhar nada: as seis tabelas com colunas de auditoria; `CHECK` de `perfil.nome`, único de `usuario_perfil.usuario_id`, `ck_usuario_uma_pessoa` sobre `usuario.paciente_id`, `usuario.medico_id` e `usuario.enfermeiro_id`, únicos desses três vínculos e de `usuario.login`, `paciente.cpf`, `medico.crm` e `enfermeiro.coren`, exclusões `CASCADE`/`RESTRICT` (definições em data-model.md, "Banco do agendamento"); a carga de demonstração com os identificadores de data-model.md, "Carga de demonstração", e `usuario.senha_hash` em BCrypt custo 10 gerado a partir das senhas de research R14 — em `AGR/db/migration/V1__identidade_e_cadastros.sql` · Depende de: —
- [X] T008 Teste de schema: `ck_usuario_uma_pessoa` recusa zero e dois vínculos; dois usuários não apontam para a mesma pessoa (FR-013); todo `usuario.senha_hash` começa com `$2a$` ou `$2b$` (SC-003) — Testcontainers PostgreSQL + Flyway em `AGT/infrastructure/persistence/jpa/usuario/IdentidadeSchemaIT.java` · Depende de: T007
- [X] T009 [P] Criar o domínio do usuário: `Perfil` (enum `MEDICO`, `ENFERMEIRO`, `PACIENTE`) e `Usuario` com a fábrica `reconstituir(...)` e as invariantes de `Usuario.login`, `Usuario.perfil` e dos vínculos `Usuario.pacienteId`, `Usuario.medicoId`, `Usuario.enfermeiroId` (data-model.md, "domain"); só JDK — em `AG/domain/entity/usuario/Perfil.java` e `AG/domain/entity/usuario/Usuario.java` · Depende de: —
- [X] T010 Teste de unidade das invariantes de `reconstituir` (login vazio ou acima de 60, perfil ausente, nenhum ou dois vínculos) — em `AGT/domain/entity/usuario/UsuarioTest.java` · Depende de: T009
- [X] T011 [P] Declarar `BCryptPasswordEncoder(10)` como bean `PasswordEncoder` (research R2) — em `AG/infrastructure/crypto/PasswordEncoderConfig.java` · Depende de: —
- [X] T012 Teste: senha conferida contra hash da `V1`; senha acima de 72 bytes recusada pelo codificador (edge case da spec) — em `AGT/infrastructure/crypto/PasswordEncoderConfigTest.java` · Depende de: T011
- [X] T013 [P] Ler a chave privada PKCS#8 de `hospital.jwt.chave-privada`, derivar a pública de `RSAPrivateCrtKey` e falhar com mensagem clara se o arquivo faltar ou for inválido (research R3) — em `AG/infrastructure/token/jwt/ChavesRsa.java` · Depende de: —
- [X] T014 Declarar os beans `JwtEncoder` (`NimbusJwtEncoder` sobre `RSAKey`) e `JwtDecoder` (`NimbusJwtDecoder.withPublicKey`, validando assinatura, `exp` e `iss = agendamento-service`) — em `AG/infrastructure/token/jwt/JwtKeyConfig.java` · Depende de: T013
- [X] T015 Teste: a pública derivada confere assinatura da privada; arquivo ausente ou corrompido gera erro com a mensagem esperada, inclusive a pasta vazia que o Docker Desktop no Windows monta no lugar do arquivo ausente — em `AGT/infrastructure/token/jwt/ChavesRsaTest.java` · Depende de: T013, T016
- [X] T016 [P] Apoio de teste do agendamento: par RSA gerado na hora e gravado em arquivo temporário, propriedade `hospital.jwt.chave-privada` por `@DynamicPropertySource`, e fábrica de tokens (válido por perfil, expirado, de outra chave, adulterado, de outro emissor) — em `AGT/support/ChavesDeTeste.java` e `AGT/support/TokensDeTeste.java` · Depende de: —
- [X] T017 [P] Respostas de segurança em `ProblemDetail` (contracts/jwt-claims.md): `ProblemDetailAuthenticationEntryPoint` (401, `WWW-Authenticate` configurável por cadeia), `ProblemDetailAccessDeniedHandler` (403), `RolesClaimAuthoritiesConverter` (`roles` → `ROLE_*`) e `SegurancaProperties` (`hospital.seguranca.rotas-publicas`) — em `AG/infrastructure/api/rest/spring/security/` · Depende de: —
- [X] T018 Criar `SecurityConfig` com a cadeia JWT (`@Order(2)`): rotas públicas da propriedade, `anyRequest().authenticated()`, Resource Server com o `JwtDecoder` e o conversor, sem sessão, sem CSRF, `@EnableMethodSecurity` — em `AG/infrastructure/api/rest/spring/security/SecurityConfig.java` · Depende de: T014, T017
- [X] T019 [P] Criar `ProblemDetailAdvice` (`@RestControllerAdvice`, base dos erros REST) e `OpenApiConfig` (esquemas `basic` e `bearer`) — em `AG/infrastructure/api/rest/spring/ProblemDetailAdvice.java` e `AG/infrastructure/api/rest/spring/OpenApiConfig.java` · Depende de: —
- [X] T020 Teste de contexto do agendamento com Testcontainers PostgreSQL e a chave de teste; e teste de que o contexto não sobe sem a chave privada (edge case) — em `AGT/AgendamentoServiceApplicationIT.java` e `AGT/ContextoSemChavePrivadaIT.java` · Depende de: T007, T016, T018
- [X] T021 [P] Teste de contexto das notificações com Testcontainers MongoDB — em `NOT/NotificacaoServiceApplicationIT.java` · Depende de: T003

**Checkpoint**: banco, domínio, chaves e cadeia JWT prontos; `mvn verify` verde

---

## Phase 3: User Story 1 — Profissional obtém credencial de acesso (Priority: P1) 🎯 MVP

**Goal**: médico e enfermeiro trocam usuário e senha (Basic) por um JWT de 1 hora

**Independent Test**: `POST /api/v1/auth/token` com `dr.house` e `enf.ana` devolve token com o
perfil e o `uid`; senha errada e usuário inexistente recebem a mesma resposta 401

### Implementation for User Story 1

- [X] T022 [P] [US1] Criar as portas `IUsuarioGateway` e `ITokenGateway` e os records `CredencialDTO` e `TokenEmitidoDTO` (data-model.md, "application") — em `AG/application/gateway/` e `AG/application/dto/` · Depende de: T009
- [X] T023 [US1] Criar `CarregarCredencialUseCase` (`run(login)` → `Optional<CredencialDTO>`) e `EmitirTokenUseCase` (`run(login)` → `TokenEmitidoDTO`, `Clock`, validade de 1 h, research R4) — em `AG/application/usecase/auth/` · Depende de: T022
- [X] T024 [US1] Teste de unidade com `Clock.fixed` e gateways simulados: `expiraEm = emitidoEm + 1 h`; usuário inexistente não emite — **CA1** · teste `F1_CA1_validadeDoTokenEDeUmaHora` em `AGT/application/usecase/auth/EmitirTokenUseCaseTest.java`, e `CarregarCredencialUseCaseTest.java` no mesmo pacote · Depende de: T023
- [X] T025 [P] [US1] Criar as fronteiras do adapter: `IUsuarioDataSource`, `UsuarioData`, `ITokenEncoder`, `TokenData`, `CredencialView`, `TokenView` (data-model.md, "adapter"; `UsuarioData.perfil` com prefixo `ROLE_`) — em `AG/adapter/datasource/`, `AG/adapter/datasource/data/`, `AG/adapter/service/`, `AG/adapter/service/data/` e `AG/adapter/presenter/view/` · Depende de: —
- [X] T026 [US1] Criar `UsuarioGateway` (`UsuarioData` → `Usuario`, `ROLE_MEDICO` → `Perfil.MEDICO`), `TokenGateway` (`Usuario` → `TokenData` com `sub`, `uid`, `roles` sem prefixo, `iss`, `iat`, `exp`), `AuthPresenter` e `AuthController` (`credencialDe`, `emitir`) — em `AG/adapter/gateway/`, `AG/adapter/presenter/AuthPresenter.java` e `AG/adapter/controller/AuthController.java` · Depende de: T023, T025
- [X] T027 [US1] Testes de unidade da tradução do prefixo e dos claims (research R9) — em `AGT/adapter/gateway/UsuarioGatewayTest.java` e `AGT/adapter/gateway/TokenGatewayTest.java` · Depende de: T026
- [X] T028 [P] [US1] Mapear `usuario`, `perfil` e `usuario_perfil` (`UsuarioJpaEntity.login`, `UsuarioJpaEntity.senhaHash`, os três vínculos e `PerfilJpaEntity.nome` conforme data-model.md, "infrastructure"); `UsuarioJpaRepository` com `@Query` e `JOIN FETCH` por login; `UsuarioDataSourceJpa` implementando `IUsuarioDataSource` — em `AG/infrastructure/persistence/jpa/usuario/` · Depende de: T007, T025
- [X] T029 [US1] Teste da leitura por login contra a `V1` (com perfil carregado, login inexistente vazio) — em `AGT/infrastructure/persistence/jpa/usuario/UsuarioDataSourceJpaIT.java` · Depende de: T028
- [X] T030 [P] [US1] Criar `JwtTokenEncoder` (`ITokenEncoder` sobre o `JwtEncoder`, cabeçalho `RS256`) — em `AG/infrastructure/token/jwt/JwtTokenEncoder.java` · Depende de: T014, T025
- [X] T031 [US1] Criar `ICredencialReader` e `CredencialUserDetailsService` (só chama a porta, research R1); acrescentar ao `SecurityConfig` a cadeia Basic `@Order(1)` em `POST /api/v1/auth/token`, com `WWW-Authenticate: Basic realm="agendamento"` — em `AG/infrastructure/api/rest/spring/security/` · Depende de: T011, T018, T026
- [X] T032 [US1] Criar `AuthRestController` (`POST /api/v1/auth/token`, `Cache-Control: no-store`, contrato em contracts/auth-token.openapi.yaml) e `TokenResponse` — em `AG/infrastructure/api/rest/spring/auth/` · Depende de: T026, T031
- [X] T033 [US1] Registrar em `CompositionConfig` os beans `Clock` (UTC), `AuthController` e `ICredencialReader` (`authController::credencialDe`) — em `AG/infrastructure/main/CompositionConfig.java` · Depende de: T026, T028, T030, T031
- [X] T034 [US1] Regra ArchUnit `user_details_service_so_na_seguranca_da_api` (research R17) — em `AGT/architecture/InfrastructureModulesTest.java` · Depende de: T031
- [X] T035 [US1] Testes HTTP da emissão (Testcontainers PostgreSQL, chave de teste, token decodificado com a pública) — **CA1** `F1_CA1_medicoRecebeTokenComPerfilUidEValidadeDeUmaHora`, **CA2** `F1_CA2_enfermeiroRecebeTokenComPerfilEnfermeiro`, **CA3** `F1_CA3_senhaErradaRecebe401SemToken`, **CA4** `F1_CA4_usuarioInexistenteRecebeAMesmaRespostaDaSenhaErrada` (compara status, cabeçalhos e corpo) — em `AGT/infrastructure/api/rest/spring/auth/AuthTokenIT.java` · Depende de: T016, T032, T033

**Checkpoint**: US1 funciona sozinha — os dois profissionais obtêm token pelo compose

---

## Phase 4: User Story 2 — Paciente obtém credencial vinculada a si (Priority: P1)

**Goal**: o token do paciente traz o `pacienteId`; o dos outros perfis, não

**Independent Test**: token de `paciente.maria` com `pacienteId = a1000000-0000-4000-8000-000000000001`;
token de `dr.house` sem o claim

### Implementation for User Story 2

- [X] T036 [US2] Acrescentar `Usuario.identificacaoDePaciente()` (`Optional` com `Usuario.pacienteId` para PACIENTE, vazio para os outros, `DadosInconsistentesException` para PACIENTE sem vínculo, research R5) e criar a exceção — em `AG/domain/entity/usuario/Usuario.java` e `AG/domain/exception/DadosInconsistentesException.java` · Depende de: T009
- [X] T037 [US2] Teste de unidade de `identificacaoDePaciente()` nos três perfis e no caso inconsistente — em `AGT/domain/entity/usuario/UsuarioTest.java` · Depende de: T036
- [X] T038 [US2] `EmitirTokenUseCase` chama `identificacaoDePaciente()` antes de emitir; `TokenGateway` grava `pacienteId` só quando presente; `ProblemDetailAdvice` traduz `DadosInconsistentesException` em 500 `dados-inconsistentes` — em `AG/application/usecase/auth/EmitirTokenUseCase.java`, `AG/adapter/gateway/TokenGateway.java` e `AG/infrastructure/api/rest/spring/ProblemDetailAdvice.java` · Depende de: T026, T036, T019
- [X] T039 [US2] Testes de unidade — **CA5** `F1_CA5_tokenDoPacienteTrazPacienteId` e **CA6** `F1_CA6_tokenDoMedicoNaoTrazPacienteId` — em `AGT/adapter/gateway/TokenGatewayTest.java`; caso inconsistente em `AGT/application/usecase/auth/EmitirTokenUseCaseTest.java` · Depende de: T038
- [X] T040 [US2] Testes HTTP — **CA5** `F1_CA5_pacienteRecebeTokenComPacienteId`, **CA6** `F1_CA6_medicoRecebeTokenSemPacienteId`, e usuário PACIENTE sem cadastro (inserido no teste) recebendo 500 `dados-inconsistentes` — em `AGT/infrastructure/api/rest/spring/auth/AuthTokenIT.java` · Depende de: T035, T038

**Checkpoint**: US1 e US2 funcionam; os três perfis obtêm token

---

## Phase 5: User Story 3 — Acesso sem credencial válida é barrado nos dois serviços (Priority: P1)

**Goal**: agendamento e histórico recusam token ausente, expirado, adulterado ou de outra chave;
o histórico aceita o token do agendamento só com a chave pública

**Independent Test**: as cinco condições contra uma rota protegida de cada serviço; só o token
válido passa (research R12)

### Implementation for User Story 3

- [X] T041 [US3] Testes da cadeia JWT do agendamento em `GET /api/v1/consultas/{id}` (a rota ainda sem handler; o filtro responde antes) — **CA7** `F1_CA7_semTokenRecebe401`, **CA8** `F1_CA8_tokenExpiradoRecebe401`, **CA9** `F1_CA9_tokenAdulteradoOuDeOutraChaveRecebe401`, com corpo `ProblemDetail` e `WWW-Authenticate: Bearer` — em `AGT/infrastructure/api/rest/spring/security/ProtecaoDasRotasIT.java` · Depende de: T016, T018, T020
- [X] T042 [P] [US3] Criar a segurança do histórico: `SecurityConfig` (Resource Server, `JwtDecoder` com `hospital.jwt.chave-publica`, validação de `exp` e `iss`, rotas públicas da propriedade, `anyRequest().authenticated()`), `RolesClaimAuthoritiesConverter`, `ProblemDetailAuthenticationEntryPoint`, `ProblemDetailAccessDeniedHandler` (duplicados do agendamento de propósito, Princípio IV) — em `HI/security/` · Depende de: T002
- [X] T043 [P] [US3] Apoio de teste do histórico: par RSA gerado na hora, chave pública por `@DynamicPropertySource` e fábrica dos mesmos claims do contrato (research R16) — em `HIT/support/ChavesDeTeste.java` e `HIT/support/TokensDeTeste.java` · Depende de: —
- [X] T044 [US3] Regra ArchUnit `historico_nao_conhece_usuarios` (research R17) — em `HIT/architecture/ArchitectureTest.java` · Depende de: T042
- [X] T045 [US3] Teste de contexto do histórico com Testcontainers PostgreSQL e a chave de teste; e teste de que o contexto não sobe sem a chave pública — em `HIT/HistoricoServiceApplicationIT.java` e `HIT/ContextoSemChavePublicaIT.java` · Depende de: T042, T043
- [X] T046 [US3] Testes da verificação em `POST /graphql` — **CA7** `F1_CA7_semTokenRecebe401`, **CA8** `F1_CA8_tokenExpiradoRecebe401`, **CA9** `F1_CA9_tokenAdulteradoOuDeOutraChaveRecebe401`, **CA10** `F1_CA10_historicoAceitaTokenValidoSemCadastroDeUsuarios` (nem 401 nem 403, e nenhum bean `UserDetailsService` no contexto) — em `HIT/security/VerificacaoDoTokenIT.java` · Depende de: T042, T043, T045

**Checkpoint**: os dois serviços com API exigem token válido

---

## Phase 6: User Story 4 — Perfil limita o que cada um faz (Priority: P2)

**Goal**: a matriz de permissões do agendamento vira código e é provada; o banco recusa um
segundo perfil

**Independent Test**: cada perfil contra as expressões da matriz; inserção de segundo perfil
recusada pelo banco

### Implementation for User Story 4

- [X] T047 [P] [US4] Criar `Permissoes` com uma expressão `@PreAuthorize` por linha da matriz do agendamento (`AGENDAR`, `LER_CONSULTA`, `REMARCAR`, `CANCELAR`, `REGISTRAR_ATENDIMENTO`; research R11) — em `AG/infrastructure/api/rest/spring/security/Permissoes.java` · Depende de: T018
- [X] T048 [US4] Regra ArchUnit `pre_authorize_so_nos_rest_controllers` — em `AGT/architecture/InfrastructureModulesTest.java` · Depende de: T034, T047
- [X] T049 [US4] Testes da regra de autorização, num contexto mínimo com `@EnableMethodSecurity` e um alvo de teste anotado com as constantes, chamado com cada perfil — **CA11** `F1_CA11_pacienteNaoPodeAgendar`, **CA12** `F1_CA12_enfermeiroNaoPodeRegistrarAtendimento`, **CA13** `F1_CA13_medicoPodeRegistrarAtendimento` — em `AGT/infrastructure/api/rest/spring/security/PermissoesTest.java` · Depende de: T047
- [ ] T050 [P] [US4] Teste de que o acesso negado sai como 403 `ProblemDetail`, e não 401 (complemento de CA11 e CA12) — em `AGT/infrastructure/api/rest/spring/security/ProblemDetailAccessDeniedHandlerTest.java` · Depende de: T017
- [ ] T051 [P] [US4] Teste do perfil único no banco (`usuario_perfil.usuario_id`, data-model.md) — **CA14** `F1_CA14_bancoRecusaSegundoPerfilParaOMesmoUsuario` — em `AGT/infrastructure/persistence/jpa/usuario/PerfilUnicoIT.java` · Depende de: T007

**Checkpoint**: CA1 a CA14 com teste; as linhas da matriz que dependem de endpoint são
repetidas de ponta a ponta com F2 (Sprint 2) e F3

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: ensaio real, documentação e fechamento da sprint

- [ ] T052 Ensaiar o quickstart no compose: gerar o par RSA, `docker compose up --build`, seguir as seções 2 a 6 e registrar o resultado (pendência da Sprint 0) — em `docs/sprints/sprint-1-relatorio.md` · Depende de: T006, T035, T040, T046
- [ ] T053 [P] Atualizar a situação da implementação e a contagem de regras (57) — em `docs/DAS/DAS-agendamento.md`, `docs/DAS/DAS-historico.md`, `docs/DAS/DAS-sistema-distribuido.md`, `docs/arquitetura/agendamento-arquitetura-limpa.md` e `docs/arquitetura/historico-camadas.md` · Depende de: T034, T044, T048
- [ ] T054 [P] Marcar o checklist da Sprint 1 e a contagem de regras no RNF7 — em `docs/roadmap.md` · Depende de: T052
- [ ] T055 Rodar `/speckit-analyze` sobre spec, plan e tasks da F1 e corrigir as divergências encontradas — em `specs/001-autenticacao/` · Depende de: T051, T052
- [ ] T056 Atualizar o README: geração do par RSA, usuários e senhas de demonstração (research R14), `POST /api/v1/auth/token` com exemplo, as 57 regras e o estado da Sprint 1; se a implementação tiver tomado decisão nova, registrar o ADR em `docs/adr/` — em `README.md` · Depende de: T052, T053, T055

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: sem dependências; T006 espera T001, T002, T003 e T005.
- **Foundational (Phase 2)**: bloqueia todas as histórias. T007, T009, T011, T013, T016, T017,
  T019 podem começar juntas.
- **US1 (Phase 3)**: depois da fundação. É o MVP.
- **US2 (Phase 4)**: depende de US1 (estende `EmitirTokenUseCase`, `TokenGateway` e `AuthTokenIT`).
- **US3 (Phase 5)**: depende só da fundação para o lado do agendamento (T041) e só do Setup
  para o lado do histórico (T042–T046); pode correr em paralelo com US1.
- **US4 (Phase 6)**: depende da fundação; T048 espera a regra de US1 (T034) por tocar o mesmo
  arquivo.
- **Polish (Phase 7)**: depois de todas as histórias; T056 (README) é a última.

### User Story Dependencies

```text
Setup ─► Fundação ─┬─► US1 ─► US2 ─┐
                   ├─► US3 ────────┼─► Polish (… T056 README)
                   └─► US4 ────────┘
Setup ─► US3 (lado do histórico: T042–T046)
```

### Within Each User Story

- Portas e DTOs antes dos casos de uso; casos de uso antes do adapter; adapter antes da
  infraestrutura que o liga; teste logo depois do código que prova.
- Cada tarefa fecha com `./mvnw -B -ntp verify` verde e um commit que cita o seu identificador.

### Parallel Opportunities

- Setup: T001, T002, T003, T004 e T005.
- Fundação: T007, T009, T011, T013, T016, T017, T019, T021.
- US1: T022, T025 e T028 (camadas diferentes); T030 junto com T026.
- US3: T042 e T043, e o lado do histórico inteiro em paralelo com US1.
- US4: T047, T050 e T051.

---

## Parallel Example: User Story 1

```text
Task: "T022 Criar IUsuarioGateway, ITokenGateway, CredencialDTO e TokenEmitidoDTO em AG/application/"
Task: "T025 Criar IUsuarioDataSource, UsuarioData, ITokenEncoder, TokenData e as views em AG/adapter/"
Task: "T028 Mapear usuario, perfil e usuario_perfil em AG/infrastructure/persistence/jpa/usuario/"
```

## Parallel Example: User Story 3

```text
Task: "T042 Criar a segurança do histórico em HI/security/"
Task: "T043 Apoio de teste do histórico em HIT/support/"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1 e Phase 2.
2. Phase 3 (US1): médico e enfermeiro obtêm token.
3. **Validar**: quickstart, seções 3 e 4, com `dr.house` e `enf.ana`.

### Incremental Delivery

1. Setup + Fundação → os três serviços sobem; cadeia JWT ativa.
2. US1 → token para profissionais (MVP).
3. US2 → token do paciente com `pacienteId`.
4. US3 → recusa nos dois serviços (o lado do histórico pode vir antes, em paralelo).
5. US4 → matriz como código e perfil único.
6. Polish → ensaio no compose, documentos, `/speckit-analyze` e README.

### Rastreabilidade critério → tarefa

| CA | Teste | Tarefa |
| --- | --- | --- |
| CA1 | `F1_CA1_medicoRecebeTokenComPerfilUidEValidadeDeUmaHora`, `F1_CA1_validadeDoTokenEDeUmaHora` | T035, T024 |
| CA2 | `F1_CA2_enfermeiroRecebeTokenComPerfilEnfermeiro` | T035 |
| CA3 | `F1_CA3_senhaErradaRecebe401SemToken` | T035 |
| CA4 | `F1_CA4_usuarioInexistenteRecebeAMesmaRespostaDaSenhaErrada` | T035 |
| CA5 | `F1_CA5_pacienteRecebeTokenComPacienteId`, `F1_CA5_tokenDoPacienteTrazPacienteId` | T040, T039 |
| CA6 | `F1_CA6_medicoRecebeTokenSemPacienteId`, `F1_CA6_tokenDoMedicoNaoTrazPacienteId` | T040, T039 |
| CA7 | `F1_CA7_semTokenRecebe401` (agendamento e histórico) | T041, T046 |
| CA8 | `F1_CA8_tokenExpiradoRecebe401` (agendamento e histórico) | T041, T046 |
| CA9 | `F1_CA9_tokenAdulteradoOuDeOutraChaveRecebe401` (agendamento e histórico) | T041, T046 |
| CA10 | `F1_CA10_historicoAceitaTokenValidoSemCadastroDeUsuarios` | T046, T044 |
| CA11 | `F1_CA11_pacienteNaoPodeAgendar` | T049, T050 |
| CA12 | `F1_CA12_enfermeiroNaoPodeRegistrarAtendimento` | T049, T050 |
| CA13 | `F1_CA13_medicoPodeRegistrarAtendimento` | T049 |
| CA14 | `F1_CA14_bancoRecusaSegundoPerfilParaOMesmoUsuario` | T051 |

---

## Notes

- [P] = arquivos diferentes, sem dependência pendente.
- Nenhuma tarefa cria endpoint de F2 ou F3 nem classe de pessoa no domínio (Princípio I,
  research R11 e R13).
- Nenhuma chave entra em `src/test`: os pares de teste são gerados em memória (T016, T043).
- Branch da implementação: a partir da `main`, no padrão `feature/`; um commit por tarefa.
