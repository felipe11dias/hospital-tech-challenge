# ADR-018 — Código em inglês

- **Status**: Aceita
- **Data**: 2026-12-19
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** tudo o que é nome no código fica em inglês: pacotes, classes, métodos, variáveis, testes, tabelas, colunas, propriedades de configuração, campos e rotas do contrato e os nomes dos serviços. Texto para pessoas fica em português: comentários, Javadoc, logs, mensagens de erro, `title` e `detail` do `ProblemDetail` e a documentação.

## Contexto

Até a Sprint 1, o código misturava os dois idiomas. As bibliotecas, as anotações e os sufixos
dos papéis arquiteturais vêm em inglês (`UseCase`, `Gateway`, `Repository`, `JpaEntity`,
`RestController`), e os nomes do domínio vinham em português (`Usuario`, `Perfil`,
`EmitirTokenUseCase`, `CarregarCredencialUseCase`, `buscarPorLogin`). O resultado eram nomes
como `IUsuarioDataSource` e `UsuarioJpaRepository`, metade em cada idioma. O mesmo valia para o
banco (`usuario_perfil`, `senha_hash`), para a configuração (`hospital.jwt.chave-privada`), para
o contrato (`expiraEm`, `pacienteId`, `/problemas/nao-autenticado`) e para os módulos
(`agendamento-service`).

A mistura obriga quem lê a alternar de idioma dentro de um mesmo nome, e quem escreve a decidir,
a cada identificador novo, qual idioma usar. O domínio só tem três sprints de código; trocar
agora custa uma migração, enquanto trocar depois das consultas, da caixa de saída e dos
consumidores custaria várias.

## Decisão

**Em inglês, todo nome que o código define:**

1. **Java:** pacotes, classes, interfaces, records, enums e as suas constantes, métodos,
   campos, parâmetros, variáveis locais e os nomes dos métodos de teste. O prefixo do critério
   de aceite fica como está (`F1_CA5_patientReceivesTokenWithPatientId`), porque é o código do
   critério na spec. As regras ArchUnit seguem a mesma regra
   (`history_does_not_know_users`).
2. **Banco:** tabelas, colunas, restrições e índices. A tabela de usuários se chama
   `user_account`, porque `user` é palavra reservada no PostgreSQL. As authorities gravadas
   seguem o enum: `ROLE_DOCTOR`, `ROLE_NURSE`, `ROLE_PATIENT`. A V1 foi reescrita no lugar
   (`V1__identity_and_people.sql`), o que só é aceitável porque nenhum ambiente fora do
   desenvolvimento a aplicou: os bancos do compose nascem de novo, com nomes novos.
3. **Configuração:** propriedades próprias (`hospital.jwt.private-key`,
   `hospital.jwt.public-key`, `hospital.security.public-routes`), nomes de banco, de serviço no
   compose, de alvo no Dockerfile, de imagem e de módulo Maven.
4. **Contrato:** campos JSON (`token`, `type`, `expiresAt`), claims próprios do JWT
   (`patientId`), valores de perfil no claim `roles` (`DOCTOR`, `NURSE`, `PATIENT`), emissor
   (`scheduling-service`), realm do HTTP Basic (`scheduling`), o final da URI de tipo do
   `ProblemDetail` (`https://hospital.example/problems/invalid-credentials`) e os caminhos das
   rotas (`/api/v1/appointments`).
5. **Ferramentas:** scripts e variáveis da collection do Postman (`postman/tools/run.sh`,
   `doctorToken`, `expiredToken`).

**Em português, todo texto escrito para pessoas:** comentários e Javadoc, mensagens de log e de
exceção, `title` e `detail` do `ProblemDetail`, nomes das pastas e das requisições da collection,
mensagens das verificações da collection e toda a documentação (specs, ADR, DAS, README,
roadmap). Dados de demonstração também ficam como estão: os logins `dr.house`, `enf.ana` e
`paciente.maria`, as senhas e os nomes das pessoas.

### Glossário

A tradução de cada termo do domínio é uma só. Nome novo usa este glossário, e um termo que não
está aqui entra nele no mesmo commit que o usa.

| Português | Inglês | Exemplos |
| --- | --- | --- |
| agendamento (serviço) | scheduling | `scheduling-service`, `br.com.fiap.hospital.scheduling` |
| histórico | history | `history-service` |
| notificação | notification | `notification-service` |
| consulta | appointment | `/api/v1/appointments`, `appointmentId` |
| agendar, remarcar, cancelar consulta | schedule, reschedule, cancel appointment | `Permissions.SCHEDULE_APPOINTMENT` |
| atendimento | encounter | `Permissions.RECORD_ENCOUNTER` |
| paciente | patient | `patient`, `patientId` |
| médico | doctor | `doctor`, `Role.DOCTOR` |
| enfermeiro, enfermeira | nurse | `nurse`, `Role.NURSE` |
| usuário | user | `User`, `user_account` |
| perfil | role | `Role`, `user_role` |
| cadastro de pessoa | person | `checkPersonMatchesRole` |
| credencial | credential | `CredentialView`, `ICredentialReader` |
| senha | password | `password_hash` |
| emitir (token) | issue | `IssueTokenUseCase`, `issuedAt` |
| expira em | expires at | `expiresAt` |
| carregar | load | `LoadCredentialUseCase` |
| dados inconsistentes | inconsistent data | `InconsistentDataException`, `inconsistent-data` |
| chave privada, chave pública | private key, public key | `RsaKeys`, `hospital.jwt.private-key` |
| rotas públicas | public routes | `hospital.security.public-routes` |
| lembrete | reminder | — |
| caixa de saída | outbox | — |
| especialidade | specialty | `doctor.specialty` |
| data de nascimento | birth date | `patient.birth_date` |
| carga inicial | initial load | `created_by = 'initial-load'` |
| anúncio (evento publicado) | announcement | `AppointmentAnnouncement`, `IAnnouncementPublisher` |
| envio | dispatch, send | `DispatchService.sendDue` |
| período, página, tamanho | period, page, size | `patientHistory(period: UPCOMING, page: 0, size: 20)` |
| observações | notes | `encounter.notes` |
| motivo | reason | `appointment.reason`, `failureReason` |
| destinatário | recipient | `notification.recipient` |

Os tipos de `ProblemDetail` ficam assim:

| Antes | Agora |
| --- | --- |
| `nao-autenticado` | `unauthenticated` |
| `credenciais-invalidas` | `invalid-credentials` |
| `acesso-negado` | `access-denied` |
| `dados-inconsistentes` | `inconsistent-data` |
| `erro-interno` | `internal-error` |
| `nao-encontrado` | `not-found` |
| `metodo-nao-permitido` | `method-not-allowed` |

### Documentos anteriores

Os ADR aceitos não mudam ([formato](README.md#formato)), e os registros do que já aconteceu
também não: o relatório da Sprint 0, os prompts do Spec Kit, a spec, a pesquisa e as tarefas da
F1. Os nomes de código que eles citam em português se leem por este glossário: o
`EmitirTokenUseCase` do ADR-007 é o `IssueTokenUseCase`, e a tabela `usuario_perfil` do ADR-013
é a `user_role`.

Os documentos vivos passam a citar os nomes novos: README, DAS, `docs/arquitetura`, o modelo de
dados em `docs/db` (DBML e imagens, nas quatro versões), os diagramas C4, o roadmap, o plano, o
modelo de dados, os contratos e o quickstart da F1, o relatório da Sprint 1 e a pasta `postman/`.
Os nomes que esses documentos citam para as próximas sprints (`AppointmentController`, o tópico
`hospital.appointments.events`, a query `patientHistory`) já estão traduzidos por este glossário,
e as specs da F2 à F6 se leem por ele até que cada plano seja escrito.

## Alternativas consideradas

**Manter a mistura.** Recusada: é o problema que motivou a decisão, e cresce a cada sprint.

**Tudo em português, inclusive os nomes técnicos.** Recusada: os sufixos dos papéis
arquiteturais, as anotações e as APIs das bibliotecas estão em inglês, e as regras ArchUnit
dependem desses sufixos. Traduzi-los afastaria o código da documentação do Spring e das aulas.

**Tudo em inglês, inclusive comentários e mensagens.** Recusada: a equipe, o avaliador e a
documentação escrevem em português, e as mensagens de erro são lidas por usuários brasileiros.

**Traduzir só o Java e deixar banco, configuração e contrato.** Recusada: o nome da coluna, a
propriedade e o campo JSON aparecem no código (`@Column`, `@Value`, records do contrato), e a
mistura só mudaria de lugar.

## Consequências

- O contrato da F1 muda: quem guardou um token antigo ou lê `expiraEm` precisa pedir um token
  novo e ler `expiresAt`. Não há cliente fora deste repositório, então a mudança não tem versão
  de transição.
- Os bancos locais antigos ficam órfãos: os volumes `db-agendamento-data`, `db-historico-data` e
  `db-notificacao-data` não são mais usados pelo compose e podem ser apagados pelo dono da
  máquina com `docker volume rm`.
- Um nome novo em português no código é defeito de revisão, como um nome fora do papel do
  pacote. O glossário acima é a fonte do termo.
- A constituição muda junto (3.0.0): o Princípio VI mandava os nomes do domínio em português, e
  agora manda todo nome de código em inglês.
- Os planos das sprints seguintes traduzem, ao serem escritos, os nomes que as specs já
  previam (`Consulta` vira `Appointment`, `CaixaDeSaida` vira `Outbox`).

## Referências

- [ADR-002](ADR-002-arquitetura-limpa-no-agendamento.md), [ADR-003](ADR-003-camadas-no-historico.md)
  e [ADR-004](ADR-004-camadas-no-notificacoes.md): os sufixos de papel que as regras ArchUnit
  conferem.
- [ADR-007](ADR-007-jwt-rs256-emitido-pelo-agendamento.md): os claims do token, agora com
  `patientId` e o emissor `scheduling-service`.
- [ADR-013](ADR-013-identidade-perfis-e-cadastro-por-tipo-de-pessoa.md): o modelo de identidade,
  agora com as tabelas `role`, `user_account` e `user_role`.
- PostgreSQL, [palavras-chave reservadas](https://www.postgresql.org/docs/current/sql-keywords-appendix.html)
  (`user`).
