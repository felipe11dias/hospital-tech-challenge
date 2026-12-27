# Modelo de dados — F1 Autenticação e perfis de acesso

**Plano**: [plan.md](plan.md) · **Fonte do schema**: [`docs/db/v1-identidade-e-cadastros.dbml`](../../docs/db/v1-identidade-e-cadastros.dbml)
e [`docs/db/README.md`](../../docs/db/README.md) (ADR-013)

Este documento não redesenha tabela nem coluna: ele diz como o modelo v1 vira migração, quais
classes o representam em cada camada do agendamento e o que o histórico guarda (nada).

## Banco do agendamento

Migração `V1__identity_and_people.sql`, em `scheduling-service/src/main/resources/db/migration/`. Seis tabelas, exatamente as do
DBML v1: `role`, `user_account`, `user_role`, `patient`, `doctor`, `nurse`, com as
colunas de auditoria (`created_at`, `last_updated_at`, `created_by`, `last_updated_by`).

Garantias que o DBML descreve em nota e a migração escreve:

| Garantia | SQL | Requisito |
| --- | --- | --- |
| Domínio fechado do perfil | `role.name varchar(30)` + `CHECK (name IN ('ROLE_DOCTOR','ROLE_NURSE','ROLE_PATIENT'))`, nunca `CREATE TYPE` | ADR-013; convenção de domínio fechado em `docs/db` |
| Um perfil por usuário | `uk_user_role_user` (único em `user_role.user_id`) | FR-001, **CA14** |
| Um cadastro de pessoa por usuário | `ck_user_account_one_person CHECK (num_nonnulls(patient_id, doctor_id, nurse_id) = 1)` | FR-013 |
| Dois usuários não apontam para a mesma pessoa | `uk_user_account_patient`, `uk_user_account_doctor`, `uk_user_account_nurse` | FR-013 |
| Login único | `user_account.login unique` | FR-001 |
| Identificação de pessoa única | `patient.cpf`, `doctor.crm`, `nurse.coren` únicos | `docs/db`, pontos fixados |
| Exclusão | `user_role` em `CASCADE` com o usuário; perfil e pessoas em `RESTRICT` | `docs/db` |
| Chave primária | `uuid DEFAULT gen_random_uuid()` (nativo no PostgreSQL 16) | `docs/db` |

A coerência entre perfil e vínculo (`ROLE_PATIENT` exige `patient_id`, `ROLE_DOCTOR` exige
`doctor_id`, `ROLE_NURSE` exige `nurse_id`; FR-013) não cabe em `CHECK`, porque o perfil
está em outra tabela: é verificada na emissão do token, por `User.checkPersonMatchesRole()`
(research R5).

### Carga de demonstração

Identificadores fixos, para a collection do Postman e os testes. `created_by` e
`last_updated_by` = `carga-inicial`.

| Tabela | `id` | Dados |
| --- | --- | --- |
| `patient` | `a1000000-0000-4000-8000-000000000001` | Maria Souza · CPF `52998224725` · nascida em 1985-04-12 · `11987654321` · `maria@exemplo.com` |
| `doctor` | `b1000000-0000-4000-8000-000000000001` | Gregory House · CRM `CRM-SP 123456` · Clínica médica |
| `nurse` | `c1000000-0000-4000-8000-000000000001` | Ana Lima · COREN `COREN-SP 654321` |
| `user_account` | `d1000000-0000-4000-8000-000000000001` | `dr.house` → `doctor_id` |
| `user_account` | `d1000000-0000-4000-8000-000000000002` | `enf.ana` → `nurse_id` |
| `user_account` | `d1000000-0000-4000-8000-000000000003` | `paciente.maria` → `patient_id` |
| `role` | gerado | `ROLE_DOCTOR`, `ROLE_NURSE`, `ROLE_PATIENT`, com descrição |
| `user_role` | — | cada usuário com o perfil do seu cadastro |

`password_hash` de cada usuário: BCrypt custo 10, gerado uma vez a partir das senhas de
[research R14](research.md#r14--carga-de-demonstração). O CPF é de exemplo, com dígitos
verificadores válidos, para a validação de CPF que a F2 traz.

## Classes do agendamento por camada

### domain

| Classe | Pacote | Conteúdo e invariantes |
| --- | --- | --- |
| `User` | `domain.entity.user` | `id` (UUID), `login`, `passwordHash`, `role`, `patientId`, `doctorId`, `nurseId` (anuláveis), `createdAt`, `lastUpdatedAt`. Construtor privado e duas fábricas, no padrão das entidades da referência da Fase 2: `create(...)` (novo, sem id nem auditoria) e `restore(...)` (gravado, com id e auditoria); as duas passam pelos setters, que revalidam: `setLogin` (não vazio, até 60 caracteres), `changePasswordHash`, `setRole` e `linkPerson` (exatamente um vínculo). Acessores `getX()`; violação → `InvariantViolationException`. `patientIdentification()`: `Optional` com o `patientId` para PATIENT; vazio para os outros; `InconsistentDataException` para PATIENT sem `patientId` (FR-005, edge case). |
| `Role` | `domain.entity.user` | `enum`: `DOCTOR`, `NURSE`, `PATIENT`. Sem prefixo. `from(String)` recusa nome desconhecido com `InvariantViolationException`. |
| `Guard` | `domain` | `requireNonNull`, `requireNonBlank` (devolve o texto aparado), `require`, `trimToNull`; toda violação é `InvariantViolationException`. |
| `DomainException`, `InvariantViolationException` | `domain.exception` | Base abstrata das exceções de negócio; invariante violada (uma `IllegalArgumentException`). |
| `InconsistentDataException` | `domain.exception` | Filha de `DomainException`: defeito de dado do servidor (research R5). |

### application

| Classe | Pacote | Papel |
| --- | --- | --- |
| `IUserGateway` | `application.gateway` | `Optional<User> findByLogin(String login)` |
| `ITokenGateway` | `application.gateway` | `String issue(User user_account, Instant issuedAt, Instant expiresAt)` |
| `LoadCredentialUseCase` | `application.usecase.auth` | `run(String login)` → `Optional<CredentialDTO>` |
| `IssueTokenUseCase` | `application.usecase.auth` | `run(String login)` → `IssuedTokenDTO`; usa `Clock`, validade de 1 h, chama `patientIdentification()` antes de emitir |
| `CredentialDTO` | `application.dto` | `record (String login, String passwordHash, Role role)` |
| `IssuedTokenDTO` | `application.dto` | `record (String token, Instant expiresAt)` |

### adapter

| Classe | Pacote | Papel |
| --- | --- | --- |
| `AuthController` | `adapter.controller` | `credentialOf(login)` → `Optional<CredentialView>`; `issue(login)` → `TokenView`. Monta gateways e casos de uso a cada chamada, como a referência da Fase 2. |
| `UserGateway` | `adapter.gateway` | implementa `IUserGateway`: `UserData` → `User`, `ROLE_DOCTOR` → `Role.DOCTOR` |
| `TokenGateway` | `adapter.gateway` | implementa `ITokenGateway`: `User` → `TokenData` (claims do [contrato](contracts/jwt-claims.md)) → `ITokenEncoder` |
| `IUserDataSource` | `adapter.datasource` | `Optional<UserData> findByLogin(String login)` |
| `UserData` | `adapter.datasource.data` | `record (UUID id, String login, String passwordHash, String role, UUID patientId, UUID doctorId, UUID nurseId, Instant createdAt, Instant lastUpdatedAt)`; `role` com prefixo, como no banco |
| `ITokenEncoder` | `adapter.service` | `String encode(TokenData data)` |
| `TokenData` | `adapter.service.data` | `record (String sub, String uid, List<String> roles, String patientId, String iss, Instant issuedAt, Instant expiresAt)` |
| `AuthPresenter` | `adapter.presenter` | `CredentialDTO` → `CredentialView`; `IssuedTokenDTO` → `TokenView` |
| `CredentialView` | `adapter.presenter.view` | `record (String login, String passwordHash, String authority)` — `authority` com `ROLE_` |
| `TokenView` | `adapter.presenter.view` | `record (String token, String type, Instant expiresAt)` |

### infrastructure

| Classe | Pacote | Papel |
| --- | --- | --- |
| `AuditableJpaEntity` | `infrastructure.persistence.jpa.audit` | `@MappedSuperclass` com `created_at`, `last_updated_at`, `created_by` e `last_updated_by`, só leitura na F1. |
| `UserJpaEntity`, `RoleJpaEntity` | `infrastructure.persistence.jpa.user` | Herdam `AuditableJpaEntity`; mapeiam `user_account` e `role`; o vínculo `user_role` é `@ManyToMany` com `@JoinTable`, lido junto (`JOIN FETCH`). Os vínculos de pessoa são colunas UUID, sem entidade de pessoa nesta sprint (research R13). |
| `UserJpaRepository` | idem | `Spring Data`: `findByLoginWithRole(login)` |
| `UserDataSourceJpa` | idem | implementa `IUserDataSource`; `UserJpaEntity` → `UserData` |

As entidades JPA validam contra a `V1` (`ddl-auto: validate`): só as colunas mapeadas são
conferidas, então as tabelas de pessoa podem existir sem entidade.

## Banco do histórico

Nenhuma tabela nesta sprint (FR-011: o histórico não tem cadastro de usuários). A `V1` do
histórico é da F5 (`V1__appointment_history.sql`, Sprint 4).

## Do banco ao token

```text
user_account.login ─────────────────────────────► sub
user_account.id ────────────────────────────────► uid
role.name 'ROLE_PATIENT' ─► Role.PATIENT ─► roles ["PATIENT"] ─► authority ROLE_PATIENT (verificador)
user_account.patient_id ───────────────────────► patientId   (só PATIENT)
constante ─────────────────────────────────► iss = scheduling-service
Clock + 1 h ───────────────────────────────► iat, exp
```
