# Feature Specification: F1 — Autenticação e perfis de acesso

**Feature Branch**: `001-autenticacao`

**Created**: 2026-12-16 · **Constituição**: 2.0.0

**Status**: Aprovada para planejamento (`/speckit-plan`)

**Serviços**: `agendamento-service` (emissor: cadastro de usuários, troca de credenciais por
token) e `historico-service` (verificador: aceita o token só com a chave pública). O
`notificacao-service` não expõe API de negócio e fica fora.

**Input**: User description: "Autenticação com Spring Security e acesso controlado por perfil
MÉDICO, ENFERMEIRO e PACIENTE. Usuários com perfil único, senha protegida por hash, carga inicial
de usuários de demonstração. O cliente troca usuário e senha, por autenticação básica, por um
token de curta duração emitido pelo serviço de agendamento, que carrega o perfil e, no caso do
paciente, a identificação do próprio paciente. O serviço de histórico aceita o mesmo token sem
conhecer o cadastro de usuários."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Profissional obtém credencial de acesso (Priority: P1)

Um médico ou enfermeiro informa usuário e senha ao serviço de agendamento e recebe uma credencial
de acesso temporária. Com ela, usa as operações do seu perfil nos dois serviços que expõem API,
sem reenviar a senha.

**Why this priority**: sem credencial não existe nenhuma outra operação. É a porta de entrada de
F2 a F5 e o primeiro requisito do enunciado.

**Independent Test**: autenticar cada perfil e verificar que a credencial identifica o usuário e
o perfil corretos.

**Acceptance Scenarios**:

1. **CA1** — **Given** o usuário de demonstração `dr.house` com a senha correta, **When** solicita
   a credencial informando usuário e senha, **Then** recebe sucesso e uma credencial que declara
   o perfil MEDICO, a identificação do usuário e validade de 1 hora.
2. **CA2** — **Given** o usuário `enf.ana` com a senha correta, **When** solicita a credencial,
   **Then** recebe uma credencial que declara o perfil ENFERMEIRO.
3. **CA3** — **Given** a senha incorreta para um usuário existente, **When** solicita a
   credencial, **Then** o acesso é recusado como não autenticado e nenhuma credencial é devolvida.
4. **CA4** — **Given** um usuário inexistente, **When** solicita a credencial, **Then** recebe a
   mesma resposta do caso de senha errada, sem revelar se o usuário existe.

---

### User Story 2 - Paciente obtém credencial vinculada a si (Priority: P1)

Um paciente recebe uma credencial que, além do perfil PACIENTE, carrega a identificação do
próprio paciente — a única usada depois para decidir quais consultas ele vê no histórico.

**Why this priority**: é a regra que impede um paciente de ler o histórico de outro, o risco de
privacidade mais grave do sistema.

**Independent Test**: autenticar um paciente e verificar a identificação de paciente na
credencial; autenticar um profissional e verificar que ela não existe.

**Acceptance Scenarios**:

1. **CA5** — **Given** o usuário `paciente.maria`, vinculado a um cadastro de paciente, **When**
   solicita a credencial, **Then** ela declara o perfil PACIENTE e a identificação do paciente.
2. **CA6** — **Given** um usuário de perfil MEDICO, **When** solicita a credencial, **Then** ela
   não carrega identificação de paciente.

---

### User Story 3 - Acesso sem credencial válida é barrado nos dois serviços (Priority: P1)

Qualquer chamada sem credencial, com credencial expirada, adulterada ou assinada por outra chave
é recusada antes de chegar à regra de negócio — no agendamento e no histórico.

**Why this priority**: emitir credencial sem exigi-la não protege nada; e o histórico precisa da
mesma proteção sem acesso ao cadastro de usuários.

**Independent Test**: chamar uma operação protegida de cada serviço em cinco condições (sem
credencial, expirada, adulterada, de outra chave, válida) e verificar que só a última passa.

**Acceptance Scenarios**:

1. **CA7** — **Given** nenhuma credencial, **When** chama operação protegida do agendamento ou do
   histórico, **Then** recebe recusa por falta de autenticação.
2. **CA8** — **Given** uma credencial expirada, **When** chama operação protegida, **Then** recebe
   recusa por falta de autenticação.
3. **CA9** — **Given** uma credencial alterada após a emissão ou assinada por outra chave,
   **When** chama operação protegida de qualquer dos dois serviços, **Then** recebe recusa por
   falta de autenticação.
4. **CA10** — **Given** uma credencial emitida pelo agendamento e dentro da validade, **When** é
   apresentada ao histórico, **Then** é aceita, sem que o histórico consulte cadastro de usuários.

---

### User Story 4 - Perfil limita o que cada um faz (Priority: P2)

Cada perfil só executa o que a matriz de permissões prevê. Paciente não agenda; enfermeiro não
registra atendimento.

**Why this priority**: a decisão de autorização pertence a esta spec, mas a verificação de ponta a
ponta depende das operações de F2, F3 e F5.

**Independent Test**: para cada linha da matriz, chamar a operação com cada perfil e conferir
permissão ou recusa por falta de autorização.

**Acceptance Scenarios**:

1. **CA11** — **Given** um PACIENTE autenticado, **When** tenta agendar uma consulta, **Then**
   recebe recusa por falta de autorização (e não por falta de autenticação).
2. **CA12** — **Given** um ENFERMEIRO autenticado, **When** tenta registrar o atendimento de uma
   consulta, **Then** recebe recusa por falta de autorização.
3. **CA13** — **Given** um MÉDICO autenticado, **When** registra o atendimento, **Then** a
   operação é permitida.
4. **CA14** — **Given** um usuário que já tem um perfil, **When** se tenta atribuir a ele um
   segundo perfil diretamente na base, **Then** a base recusa.

### Edge Cases

- Duas credenciais seguidas para o mesmo usuário são ambas válidas até expirar; não há revogação.
- Usuário de perfil PACIENTE sem cadastro de paciente vinculado: a emissão falha com erro de dados
  inconsistentes, porque a credencial não teria uso.
- Chave de assinatura ausente no ambiente: o agendamento não inicia, em vez de emitir credenciais
  não verificáveis. Chave pública ausente: o histórico não inicia.
- Senha com mais de 72 bytes: não vira hash (limite do BCrypt); o codificador a recusa, então
  nenhuma senha longa chega a existir na carga de demonstração.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O agendamento MUST manter um cadastro de usuários em que cada usuário tem exatamente
  um perfil, dentre MEDICO, ENFERMEIRO e PACIENTE.
- **FR-002**: Senhas MUST ser armazenadas apenas como hash com sal (BCrypt), nunca em texto puro,
  inclusive nas cargas de demonstração.
- **FR-003**: O agendamento MUST oferecer uma operação de troca de credenciais (usuário e senha)
  por um token de acesso, aceitando as credenciais no esquema de autenticação básica.
- **FR-004**: O token MUST declarar o login, a identificação estável do usuário, o seu perfil e o
  instante de expiração, com validade de 1 hora.
- **FR-005**: Para o perfil PACIENTE, o token MUST declarar a identificação do cadastro de
  paciente vinculado; para os outros perfis, MUST NOT declarar nenhuma.
- **FR-006**: O token MUST ser assinado com chave privada RSA e verificável apenas com a chave
  pública; a chave privada MUST vir de variável de ambiente ou volume e MUST NOT estar no
  repositório.
- **FR-007**: Os dois serviços com API MUST recusar, como não autenticada, toda requisição a
  operação protegida sem token, com token expirado ou com assinatura que não confira.
- **FR-008**: Cada operação MUST ser autorizada segundo a matriz de permissões abaixo, recusando
  por falta de autorização (e não de autenticação) o perfil que não pode executá-la.
- **FR-009**: A emissão MUST responder igual para senha incorreta e usuário inexistente.
- **FR-010**: O ambiente de demonstração MUST carregar ao menos um usuário de cada perfil, com o
  cadastro de pessoa correspondente, e as senhas MUST estar documentadas no README.
- **FR-011**: O histórico MUST verificar o token somente com a chave pública, sem consultar o
  cadastro de usuários.
- **FR-012**: A identificação de paciente usada em qualquer decisão de acesso MUST ser lida do
  token, e MUST NOT ser aceita como argumento vindo do cliente.
- **FR-013**: Todo usuário MUST estar vinculado a exatamente um cadastro de pessoa — Paciente,
  Médico ou Enfermeiro — do tipo do seu perfil, e dois usuários MUST NOT apontar para o mesmo
  cadastro.
- **FR-014**: A identificação do usuário no token MUST ser a que o agendamento usa para registrar
  autoria por referência (F2 FR-012, F3 FR-014).

### Matriz de permissões

| Ação | Serviço | MEDICO | ENFERMEIRO | PACIENTE | Sem credencial |
| --- | --- | --- | --- | --- | --- |
| Obter token de acesso | agendamento | permitido | permitido | permitido | não autenticado |
| Agendar consulta | agendamento | permitido | permitido | não autorizado | não autenticado |
| Ler uma consulta pelo identificador | agendamento | permitido | permitido | não autorizado | não autenticado |
| Remarcar consulta ou trocar o médico | agendamento | permitido | permitido | não autorizado | não autenticado |
| Cancelar consulta | agendamento | permitido | permitido | não autorizado | não autenticado |
| Registrar atendimento (observações e REALIZADA) | agendamento | permitido | não autorizado | não autorizado | não autenticado |
| Ver histórico de qualquer paciente | histórico | permitido | permitido | só o próprio | não autenticado |
| Ver as próprias consultas | histórico | não se aplica | não se aplica | permitido | não autenticado |

A leitura do enunciado por trás desta matriz está no ADR-011.

### Key Entities

- **Usuário**: quem acessa o sistema. Login único, hash de senha, perfil único e vínculo com
  exatamente um cadastro de pessoa. O nome exibido vem do cadastro, não do usuário.
- **Perfil**: MEDICO, ENFERMEIRO, PACIENTE.
- **Paciente**: nome, CPF, data de nascimento, telefone e e-mail opcional (F4 trata o paciente sem
  e-mail). É a identificação que viaja no token, nos anúncios e no histórico.
- **Médico**: nome, CRM e especialidade; é quem tem agenda.
- **Enfermeiro**: nome e COREN; não tem agenda nem registra atendimento, mas é autor de boa parte
  dos agendamentos.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Os três perfis de demonstração obtêm credencial na primeira tentativa, só com o
  README, em menos de 2 minutos após o ambiente subir.
- **SC-002**: 100% das linhas da matriz de permissões têm teste automatizado, e todos passam.
- **SC-003**: Nenhuma senha em texto puro no repositório ou no banco: todo hash começa com `$2a$`
  ou `$2b$` (verificação automatizada).
- **SC-004**: Nenhuma chave privada versionada, em todo o histórico do repositório.
- **SC-005**: Credencial expirada, ausente, adulterada ou de outra chave é recusada em 100% das
  tentativas, nos dois serviços.

## Assumptions

- Perfil único por usuário; acúmulo de papéis fora do escopo (a estrutura permite no futuro,
  ADR-013).
- Validade de 1 hora, sem renovação nem revogação.
- O cadastro de usuários pertence ao agendamento, o único serviço que escreve com autoria
  (ADR-001); o histórico só verifica (ADR-007).
- "Autenticação básica" é atendida na troca de credenciais; as demais operações usam o token.
- Usuários e cadastros de pessoa nascem por migração; autocadastro e cadastro pela API estão fora.
- Sem recuperação de senha, bloqueio por tentativas ou segundo fator.

## Out of Scope

- Cadastro de usuários pela API, autocadastro, recuperação de senha e revogação de token.
- API Gateway e TLS mútuo entre serviços (Fase 3, Segurança, Aula 4): só o agendamento e o
  histórico expõem API ao cliente, e os serviços não se chamam.

## Dependencies

- Formato do token (nomes dos claims) e da operação de troca: ADR-007 e o contrato REST do
  [roadmap](../../docs/roadmap.md#contratos).
- As operações da matriz são especificadas em F2, F3 e F5; a User Story 4 só é testável de ponta a
  ponta quando elas existirem.

## Rastreabilidade com o enunciado

Trechos do [enunciado](../../docs/desafio/) atendidos por esta funcionalidade:

| Trecho | Requisitos e critérios |
| --- | --- |
| §1 — "Autenticação com Spring Security: implementar autenticação básica" | FR-003, FR-007, FR-009 · CA1–CA4, CA7–CA9 |
| §1 — "cada tipo de usuário tenha acesso controlado às funcionalidades" | FR-001, FR-008, matriz de permissões · CA11–CA14 |
| §1 — "Pacientes: podem visualizar apenas as suas consultas" | FR-005, FR-012 · CA5, CA6 |
| §3 — separação em serviços (o histórico verifica sem conhecer usuários) | FR-011 · CA10 |

## Referências

Índice completo em [`docs/referencias`](../../docs/referencias/README.md).

- Decisões: [ADR-007](../../docs/adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md) (token RS256 emitido pelo agendamento), [ADR-011](../../docs/adr/ADR-011-interpretacao-das-permissoes.md) (leitura das permissões), [ADR-013](../../docs/adr/ADR-013-identidade-perfis-e-cadastro-por-tipo-de-pessoa.md) (perfis e cadastro por tipo de pessoa).
- Fase 3, Segurança em Aplicações Java: [Aula 1](../../docs/referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-01-fundamentos-de-seguranca-em-aplicacoes.pdf) (p. 8–9: `UserDetailsService`; p. 12–17: `BCryptPasswordEncoder`; p. 19–29: papéis em tabela); [Aula 2](../../docs/referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-02-autenticacao-e-autorizacao.pdf) (p. 5–8: fluxo do JWT, chave privada e pública; p. 10: token *stateless* e par RSA com OpenSSL); [Aula 3](../../docs/referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-03-introducao-a-criptografia.pdf) (p. 5–8: criptografia assimétrica); [Aula 5](../../docs/referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-05-teste-de-seguranca-e-hardening.pdf) (p. 5–6: testes automatizados de segurança).
- Projeto de referência: [`spring-security-7`](../../docs/referencias/projetos/spring-security-7/README.md) — Basic, BCrypt, `UserDetailsService`, papéis e JWT como *resource server* no Spring Boot 4.
- Normas: [RFC 7519](../../docs/referencias/normas/rfc7519.txt) (JWT), [RFC 7515](../../docs/referencias/normas/rfc7515.txt) (JWS), [RFC 7518](../../docs/referencias/normas/rfc7518.txt) (RS256).
