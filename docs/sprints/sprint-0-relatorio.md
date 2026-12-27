# Relatório da Sprint 0 — Concepção

**Período:** 2026-12-16 a 2026-12-18 · **Constituição:** [2.0.0](../../.specify/memory/constitution.md)

## 1. Resumo

A Sprint 0 decidiu e documentou a abordagem do projeto antes de qualquer código de
funcionalidade. A "Separação em mais de um serviço" do enunciado se reflete em tudo:

- **agendamento-service** em Arquitetura Limpa, com API REST;
- **historico-service** em arquitetura em camadas, com GraphQL só de leitura;
- **notificacao-service** em camadas, sem API;
- cada um com banco próprio, integrados só por eventos — Kafka para o histórico, RabbitMQ para as
  notificações.

Os três módulos já existem, cada um na sua arquitetura, com todas as dependências da stack, os
pacotes documentados e as regras ArchUnit que a provam; as funcionalidades começam na Sprint 1. A conferência de tudo o que foi decidido está na
[auditoria da concepção](../auditoria/auditoria-da-concepcao.md).

## 2. O que foi feito

| # | Passo | Resultado |
| --- | --- | --- |
| 1 | Referências | 63 e-books das Fases 1 a 3, 4 projetos de referência e 6 RFCs guardados em [`referencias/`](../referencias/README.md), com o uso de cada um no projeto |
| 2 | Leitura das fontes | Enunciado, texto das aulas extraído com página, estrutura e regras ArchUnit dos projetos de referência |
| 3 | Esclarecimentos | REST no agendamento; registro clínico no agendamento; camadas no histórico; Kafka no histórico e RabbitMQ nas notificações ([prompts](../sdd/prompts-spec-kit.md#sprint-0--concepção-2026-12-16)) |
| 4 | Constituição | 2.0.0: arquitetura por serviço verificada em build (VI), um banco por serviço e integração só por eventos (IV), caixa de saída por canal (V) |
| 5 | ADRs | 15 registros, cada um com alternativas recusadas e referências ([índice](../adr/README.md)) |
| 6 | Specs | F1 a F6 com códigos de critério, o serviço de cada uma e as aulas de apoio; checklists de qualidade validados |
| 7 | Modelo de dados | [`docs/db`](../db/README.md): DBML por versão, imagens geradas e o documento do MongoDB |
| 8 | Arquitetura | [`roadmap.md`](../roadmap.md), [`arquitetura/`](../arquitetura/README.md), [`DAS/`](../DAS/DAS-sistema-distribuido.md) e [`c4/`](../c4/) |
| 9 | Infraestrutura | `docker-compose.yml` com os três bancos, Kafka (KRaft) e a sua interface, RabbitMQ e Mailpit; `pom.xml` pai com ArchUnit, Mongock e afins no `dependencyManagement`; CI com `mvn verify` e varredura de segredos |
| 10 | Auditoria | [`auditoria-da-concepcao.md`](../auditoria/auditoria-da-concepcao.md): leitura do enunciado, fontes, consistência entre artefatos, achados e pendências |
| 11 | Projetos | `agendamento-service` (Arquitetura Limpa: `domain`, `application`, `adapter`, `infrastructure`), `historico-service` e `notificacao-service` (camadas), cada um com as dependências da stack e um `package-info` por pacote |
| 12 | ArchUnit | 54 regras: agendamento 28 (`ArchitectureTest` com anéis e nomes; `InfrastructureModulesTest` com módulos e bibliotecas), histórico 14, notificações 12; `allowEmptyShould(true)` para valerem desde o pacote vazio |
| 13 | Revisão final | DAS na versão 1.0 com resumo para o arquiteto; parâmetros técnicos fixados; ADRs com resumo de uma linha; pontos do modelo de dados confirmados |
| 14 | Versionamento | Cada grupo de ajustes numa branch própria, com commit no modelo de merge request, push e merge na `main` |

## 3. Verificação da definição de pronto

| Critério | Como foi verificado | Resultado |
| --- | --- | --- |
| `mvn verify` passa nos três módulos | `./mvnw -B -ntp verify` com JDK 21 | **BUILD SUCCESS**; 54 regras ArchUnit verdes |
| As regras ArchUnit pegam violação | classe de domínio com anotação do Spring e controller do histórico acessando repositório, inseridas e removidas | o build quebrou nas regras certas (anéis, framework fora da infraestrutura, camadas) |
| O compose descreve só a infraestrutura | `docker compose config --quiet` e `--services` | válido; `db-agendamento`, `db-historico`, `db-notificacao`, `kafka`, `kafka-ui`, `mailpit`, `rabbitmq` |
| A infraestrutura sobe | `docker compose up -d` | **não verificado**: o Docker Desktop não estava em execução |
| Todo link interno resolve | verificador de links e âncoras sobre os `.md` do projeto (fora as cópias dos projetos de referência) | 0 problemas |
| As citações de aula apontam o arquivo e a página certos | conferência por amostragem contra o texto extraído dos e-books | conferidas; páginas do KRaft e do Teorema CAP corrigidas |
| Nenhum dado pessoal nos documentos | busca por e-mail, RM e nome da marca d'água nos `.md` | nenhum |
| As imagens do modelo derivam do DBML | `python docs/db/tools/dbml_para_svg.py` | regeneradas, sem diferença |

## 4. Decisões tomadas durante a sprint

- **REST no agendamento, GraphQL só no histórico** ([ADR-005](../adr/ADR-005-rest-no-agendamento-graphql-no-historico.md)),
  com `ETag`/`If-Match` para a edição concorrente (F3 FR-015).
- **Registro clínico no agendamento**, chegando ao histórico pelo anúncio
  ([ADR-011](../adr/ADR-011-interpretacao-das-permissoes.md)); o histórico não tem mutations
  (F5 FR-016).
- **Kafka para o histórico, RabbitMQ para as notificações**
  ([ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)): ordem por consulta
  e reconstrução de um lado; ack, retry e DLQ por mensagem do outro. A caixa de saída registra uma
  entrega por canal (F2 FR-010).
- **Claim `uid` no token** ([ADR-007](../adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md)), para a
  autoria por referência sem consulta extra.

## 5. Pendências e riscos

| Item | Tipo | Próximo passo |
| --- | --- | --- |
| PDFs das aulas em commits antigos da `main` (os novos ficam fora do Git) | risco aceito | Histórico mantido por decisão do autor em 2026-12-18; a F6 FR-013 registra a exceção ([auditoria 5.1](../auditoria/auditoria-da-concepcao.md#51-e-books-com-dado-pessoal-num-repositório-público)) |
| Leitura do enunciado sobre GraphQL no agendamento | risco | Confirmar com o professor antes da Sprint 2 |
| Subida da infraestrutura não verificada | pendência | `docker compose up -d` com o Docker em execução |
| `JAVA_HOME` não definido no ambiente local | observação | O build rodou apontando para o JDK 21 instalado; o CI não é afetado |

## 6. Como conferir esta sprint

```powershell
./mvnw -B -ntp verify
```

```powershell
docker compose config --services
```

```powershell
docker compose up -d
```

Depois, ler na ordem: [roadmap](../roadmap.md) → [ADRs](../adr/README.md) →
[DAS do sistema](../DAS/DAS-sistema-distribuido.md) → [specs](../../specs/constitution.md) →
[referências](../referencias/README.md) → [auditoria](../auditoria/auditoria-da-concepcao.md).
