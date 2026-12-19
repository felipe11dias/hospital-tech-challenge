# Modelo de dados — F1 Autenticação e perfis de acesso

**Plano**: [plan.md](plan.md) · **Fonte do schema**: [`docs/db/v1-identidade-e-cadastros.dbml`](../../docs/db/v1-identidade-e-cadastros.dbml)
e [`docs/db/README.md`](../../docs/db/README.md) (ADR-013)

Este documento não redesenha tabela nem coluna: ele diz como o modelo v1 vira migração, quais
classes o representam em cada camada do agendamento e o que o histórico guarda (nada).

## Banco do agendamento

Migração `V1__identidade_e_cadastros.sql`, em `agendamento-service/src/main/resources/db/migration/`. Seis tabelas, exatamente as do
DBML v1: `perfil`, `usuario`, `usuario_perfil`, `paciente`, `medico`, `enfermeiro`, com as
colunas de auditoria (`created_at`, `last_updated_at`, `created_by`, `last_updated_by`).

Garantias que o DBML descreve em nota e a migração escreve:

| Garantia | SQL | Requisito |
| --- | --- | --- |
| Domínio fechado do perfil | `perfil.nome varchar(30)` + `CHECK (nome IN ('ROLE_MEDICO','ROLE_ENFERMEIRO','ROLE_PACIENTE'))`, nunca `CREATE TYPE` | ADR-013; convenção de domínio fechado em `docs/db` |
| Um perfil por usuário | `uk_usuario_perfil_usuario` (único em `usuario_perfil.usuario_id`) | FR-001, **CA14** |
| Um cadastro de pessoa por usuário | `ck_usuario_uma_pessoa CHECK (num_nonnulls(paciente_id, medico_id, enfermeiro_id) = 1)` | FR-013 |
| Dois usuários não apontam para a mesma pessoa | `uk_usuario_paciente`, `uk_usuario_medico`, `uk_usuario_enfermeiro` | FR-013 |
| Login único | `usuario.login unique` | FR-001 |
| Identificação de pessoa única | `paciente.cpf`, `medico.crm`, `enfermeiro.coren` únicos | `docs/db`, pontos fixados |
| Exclusão | `usuario_perfil` em `CASCADE` com o usuário; perfil e pessoas em `RESTRICT` | `docs/db` |
| Chave primária | `uuid DEFAULT gen_random_uuid()` (nativo no PostgreSQL 16) | `docs/db` |

A coerência entre perfil e vínculo (`ROLE_PACIENTE` exige `paciente_id`, `ROLE_MEDICO` exige
`medico_id`, `ROLE_ENFERMEIRO` exige `enfermeiro_id`; FR-013) não cabe em `CHECK`, porque o perfil
está em outra tabela: é verificada na emissão do token, por `Usuario.conferirCadastroDoPerfil()`
(research R5).

### Carga de demonstração

Identificadores fixos, para a collection do Postman e os testes. `created_by` e
`last_updated_by` = `carga-inicial`.

| Tabela | `id` | Dados |
| --- | --- | --- |
| `paciente` | `a1000000-0000-4000-8000-000000000001` | Maria Souza · CPF `52998224725` · nascida em 1985-04-12 · `11987654321` · `maria@exemplo.com` |
| `medico` | `b1000000-0000-4000-8000-000000000001` | Gregory House · CRM `CRM-SP 123456` · Clínica médica |
| `enfermeiro` | `c1000000-0000-4000-8000-000000000001` | Ana Lima · COREN `COREN-SP 654321` |
| `usuario` | `d1000000-0000-4000-8000-000000000001` | `dr.house` → `medico_id` |
| `usuario` | `d1000000-0000-4000-8000-000000000002` | `enf.ana` → `enfermeiro_id` |
| `usuario` | `d1000000-0000-4000-8000-000000000003` | `paciente.maria` → `paciente_id` |
| `perfil` | gerado | `ROLE_MEDICO`, `ROLE_ENFERMEIRO`, `ROLE_PACIENTE`, com descrição |
| `usuario_perfil` | — | cada usuário com o perfil do seu cadastro |

`senha_hash` de cada usuário: BCrypt custo 10, gerado uma vez a partir das senhas de
[research R14](research.md#r14--carga-de-demonstração). O CPF é de exemplo, com dígitos
verificadores válidos, para a validação de CPF que a F2 traz.

## Classes do agendamento por camada

### domain

| Classe | Pacote | Conteúdo e invariantes |
| --- | --- | --- |
| `Usuario` | `domain.entity.usuario` | `id` (UUID), `login`, `senhaHash`, `perfil`, `pacienteId`, `medicoId`, `enfermeiroId` (anuláveis). Fábrica `reconstituir(...)` exige login não vazio de até 60 caracteres, perfil presente e exatamente um vínculo. `identificacaoDePaciente()`: `Optional` com o `pacienteId` para PACIENTE; vazio para os outros; `DadosInconsistentesException` para PACIENTE sem `pacienteId` (FR-005, edge case). |
| `Perfil` | `domain.entity.usuario` | `enum`: `MEDICO`, `ENFERMEIRO`, `PACIENTE`. Sem prefixo. |
| `DadosInconsistentesException` | `domain.exception` | Defeito de dado do servidor (research R5). |

### application

| Classe | Pacote | Papel |
| --- | --- | --- |
| `IUsuarioGateway` | `application.gateway` | `Optional<Usuario> buscarPorLogin(String login)` |
| `ITokenGateway` | `application.gateway` | `String emitir(Usuario usuario, Instant emitidoEm, Instant expiraEm)` |
| `CarregarCredencialUseCase` | `application.usecase.auth` | `run(String login)` → `Optional<CredencialDTO>` |
| `EmitirTokenUseCase` | `application.usecase.auth` | `run(String login)` → `TokenEmitidoDTO`; usa `Clock`, validade de 1 h, chama `identificacaoDePaciente()` antes de emitir |
| `CredencialDTO` | `application.dto` | `record (String login, String senhaHash, Perfil perfil)` |
| `TokenEmitidoDTO` | `application.dto` | `record (String token, Instant expiraEm)` |

### adapter

| Classe | Pacote | Papel |
| --- | --- | --- |
| `AuthController` | `adapter.controller` | `credencialDe(login)` → `Optional<CredencialView>`; `emitir(login)` → `TokenView`. Monta gateways e casos de uso a cada chamada, como a referência da Fase 2. |
| `UsuarioGateway` | `adapter.gateway` | implementa `IUsuarioGateway`: `UsuarioData` → `Usuario`, `ROLE_MEDICO` → `Perfil.MEDICO` |
| `TokenGateway` | `adapter.gateway` | implementa `ITokenGateway`: `Usuario` → `TokenData` (claims do [contrato](contracts/jwt-claims.md)) → `ITokenEncoder` |
| `IUsuarioDataSource` | `adapter.datasource` | `Optional<UsuarioData> buscarPorLogin(String login)` |
| `UsuarioData` | `adapter.datasource.data` | `record (UUID id, String login, String senhaHash, String perfil, UUID pacienteId, UUID medicoId, UUID enfermeiroId)`; `perfil` com prefixo, como no banco |
| `ITokenEncoder` | `adapter.service` | `String codificar(TokenData dados)` |
| `TokenData` | `adapter.service.data` | `record (String sub, String uid, List<String> roles, String pacienteId, String iss, Instant emitidoEm, Instant expiraEm)` |
| `AuthPresenter` | `adapter.presenter` | `CredencialDTO` → `CredencialView`; `TokenEmitidoDTO` → `TokenView` |
| `CredencialView` | `adapter.presenter.view` | `record (String login, String senhaHash, String authority)` — `authority` com `ROLE_` |
| `TokenView` | `adapter.presenter.view` | `record (String token, String tipo, Instant expiraEm)` |

### infrastructure

| Classe | Pacote | Papel |
| --- | --- | --- |
| `UsuarioJpaEntity`, `PerfilJpaEntity` | `infrastructure.persistence.jpa.usuario` | Mapeiam `usuario` e `perfil`; o vínculo `usuario_perfil` é `@ManyToMany` com `@JoinTable`, lido junto (`JOIN FETCH`). Os vínculos de pessoa são colunas UUID, sem entidade de pessoa nesta sprint (research R13). |
| `UsuarioJpaRepository` | idem | `Spring Data`: `findByLoginComPerfil(login)` |
| `UsuarioDataSourceJpa` | idem | implementa `IUsuarioDataSource`; `UsuarioJpaEntity` → `UsuarioData` |

As entidades JPA validam contra a `V1` (`ddl-auto: validate`): só as colunas mapeadas são
conferidas, então as tabelas de pessoa podem existir sem entidade.

## Banco do histórico

Nenhuma tabela nesta sprint (FR-011: o histórico não tem cadastro de usuários). A `V1` do
histórico é da F5 (`V1__historico_de_consultas.sql`, Sprint 4).

## Do banco ao token

```text
usuario.login ─────────────────────────────► sub
usuario.id ────────────────────────────────► uid
perfil.nome 'ROLE_PACIENTE' ─► Perfil.PACIENTE ─► roles ["PACIENTE"] ─► authority ROLE_PACIENTE (verificador)
usuario.paciente_id ───────────────────────► pacienteId   (só PACIENTE)
constante ─────────────────────────────────► iss = agendamento-service
Clock + 1 h ───────────────────────────────► iat, exp
```
