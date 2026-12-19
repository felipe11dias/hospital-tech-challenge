# Relatório da Sprint 1 — Segurança (F1)

**Período:** 2026-12-19 · **Constituição:** [2.0.0](../../.specify/memory/constitution.md) ·
**Spec:** [F1 — Autenticação e perfis de acesso](../../specs/001-autenticacao/spec.md)

## 1. Resumo

A Sprint 1 entregou a F1: o agendamento troca usuário e senha por um JWT RS256 de 1 hora, e os
dois serviços com API só deixam passar token válido.

- **agendamento-service** emite o token em `POST /api/v1/auth/token` (HTTP Basic só nessa rota) e
  protege o resto com a cadeia JWT; o token do paciente traz o `pacienteId`.
- **historico-service** verifica o token só com a chave pública, sem cadastro de usuários.
- **notificacao-service** sobe com o seu MongoDB; não tem API.
- Os três serviços sobem no `docker compose`, cada um com só a chave que lhe cabe.

Os 14 critérios de aceite (CA1 a CA14) têm teste nomeado `F1_CA<n>_…`, e as 56 tarefas de
[tasks.md](../../specs/001-autenticacao/tasks.md) foram feitas uma por commit.

## 2. O que foi feito

| Fase | Tarefas | Resultado | Merge na `main` |
| --- | --- | --- | --- |
| Preparação | T001–T006 | Perfis `local` dos três serviços, `.env.example` com os caminhos das chaves, `Dockerfile` com um alvo por serviço e os três serviços no compose | `ac990e1` |
| Fundação | T007–T021 | Migração `V1__identidade_e_cadastros.sql` com a carga de demonstração, `Usuario` e `Perfil` no domínio, BCrypt de custo 10, chaves RSA e JWT, respostas 401 e 403 em `ProblemDetail`, cadeia JWT e testes de contexto | `da15281`, `c3e9147` |
| US1 | T022–T035 | Emissão do token pela Arquitetura Limpa: portas, casos de uso, gateways, persistência JPA, cadeia Basic e `AuthRestController` | `6b5ae10` |
| US2 | T036–T040 | `Usuario.identificacaoDePaciente()`, claim `pacienteId` só no PACIENTE e 500 `dados-inconsistentes` para o PACIENTE sem cadastro de paciente | `58f52a1` |
| US3 | T041–T046 | Segurança do histórico com a chave pública e testes de CA7 a CA10 nos dois serviços | `905e64e` |
| US4 | T047–T051 | Classe `Permissoes` com a matriz do agendamento, testes de CA11 a CA14 e a regra de `@PreAuthorize` | `9c91fff` |
| Fechamento | T052–T056 | Ensaio do quickstart, documentos, análise de consistência e README | esta branch |

## 3. Ensaio do quickstart

Feito em 2026-12-19 com o [quickstart](../../specs/001-autenticacao/quickstart.md), Docker
29.6.1. Par RSA novo gerado com o OpenSSL 3.5 fora de `certs/` e passado ao compose por
`JWT_PRIVATE_KEY_FILE` e `JWT_PUBLIC_KEY_FILE`, o que também ensaiou essas variáveis.

| Seção | Verificação | Resultado |
| --- | --- | --- |
| 1 | `openssl genpkey` e `openssl rsa -pubout` | par gerado; a privada em PKCS#8 |
| 2 | `docker compose up --build -d` | 10 contêineres; infraestrutura `healthy`; `status` `UP` nos três serviços |
| 3 | Token dos três perfis | `200`, `tipo` `Bearer`, `expiraEm` 1 h à frente, `exp - iat = 3600`, `roles` e `uid` de cada um; `pacienteId` só no da `paciente.maria` (CA1, CA2, CA5, CA6) |
| 4 | Senha errada e usuário inexistente | `401` com `WWW-Authenticate: Basic realm="agendamento"`; respostas idênticas, fora a data (CA3, CA4) |
| 5 | Token nos dois serviços | histórico: sem token `401`, com token `404`, token alterado `401`; agendamento sem token `401` (CA7, CA9, CA10) |
| 6 | Arranque sem chave | agendamento e histórico saem com código 1 e a mensagem "Chave … do JWT não encontrada" |
| 7 | `./mvnw -B -ntp verify` | **BUILD SUCCESS**: 114 testes no agendamento, 25 no histórico, 13 nas notificações (119 no agendamento depois da correção da T055) |

## 4. Verificação da definição de pronto

| Critério | Como foi verificado | Resultado |
| --- | --- | --- |
| Todo critério de aceite tem teste | busca por `F1_CA` nos testes | CA1 a CA14, todos verdes |
| `mvn verify` passa nos três módulos | `./mvnw -B -ntp verify` com JDK 21, local e no CI | **BUILD SUCCESS** em cada merge |
| As regras ArchUnit valem | três regras novas, cada uma com a classe que vigia | 57 regras: agendamento 30, histórico 15, notificações 12 |
| Nenhuma chave no repositório | varredura de segredos do CI e a mesma busca local | nenhum achado (ver 5, cabeçalho PEM) |
| Nenhuma chave em todo o histórico (SC-004) | `git log --all` atrás de arquivo `.pem` adicionado e de cabeçalho de chave privada seguido de conteúdo | nenhum achado; o CI olha só a árvore atual, então esta conferência é manual |
| Spec, plano e tarefas coerentes com o código | `/speckit-analyze` na T055 | uma lacuna alta corrigida (ver 5, coerência entre perfil e cadastro) e ajustes de texto no plano |
| Tudo sobe no compose (RNF2) | seção 2 do ensaio | os três serviços e a infraestrutura de pé; pendência da Sprint 0 resolvida |
| Sem dado pessoal nos documentos | busca por e-mail e RM nos arquivos alterados | nenhum |

## 5. Decisões tomadas durante a sprint

Nenhuma pede ADR novo: todas detalham o ADR-007 e o ADR-013, ou são ajuste de implementação.

- **Nomes das variáveis das chaves.** No host, `JWT_PRIVATE_KEY_FILE` e `JWT_PUBLIC_KEY_FILE`
  (caminho do arquivo montado); no contêiner, `JWT_PRIVATE_KEY` e `JWT_PUBLIC_KEY` (o recurso que
  o Spring lê). Um nome só para as duas coisas confundiria.
- **Chave ausente no Docker Desktop do Windows.** O `create_host_path: false` não impede o Docker
  Desktop de montar uma pasta vazia no lugar do arquivo. A proteção fica no próprio serviço, que
  não sobe sem a chave; os testes cobrem a pasta no lugar do arquivo.
- **Senha acima de 72 bytes.** O BCrypt do Spring Security 7.2 a recusa ao gerar o hash; a
  conferência só olha os 72 primeiros bytes. Como nenhum hash de senha longa chega a existir, a
  regra da spec segue atendida.
- **Cabeçalho PEM no código.** A varredura de segredos do CI recusa o cabeçalho literal de chave
  privada fora do Markdown, e reprovou o primeiro merge da fundação. Nenhuma chave real tinha sido
  versionada: o cabeçalho aparecia num comentário e no PEM de pares gerados nos testes. A
  varredura ficou como estava; o código passou a montar os delimitadores em tempo de teste.
- **`JpaConfig`.** A classe de aplicação do agendamento fica em `infrastructure.main` (ADR-002),
  então o Spring Data só acha as entidades e os repositórios com `@EnableJpaRepositories` e
  `@EntityScan` apontados para `persistence.jpa`.
- **Ordem de dois pares de commits.** A T016 (apoio de testes) entrou antes da T015, que a usa; a
  T033 (composição) entrou antes da T031, que liga o `ICredencialReader`. Assim cada commit mantém
  o build verde.
- **Coerência entre perfil e cadastro.** O banco já exige exatamente um vínculo de pessoa, mas
  não enxerga o perfil. A primeira versão conferia só o PACIENTE sem paciente; a análise da T055
  mostrou que um MEDICO vinculado a um paciente receberia token, contra a FR-013. A conferência
  passou a valer para os três perfis (`Usuario.conferirCadastroDoPerfil()`), no domínio, e responde
  500, porque o defeito é do dado, não do pedido.

## 6. Pendências e riscos

| Item | Tipo | Próximo passo |
| --- | --- | --- |
| Linhas da matriz de permissões de ponta a ponta | pendência planejada | A regra está provada (CA11 a CA13); os testes pela API entram com os endpoints de F2 e F3 (Sprints 2 e 3) |
| Linhas do histórico na matriz | pendência planejada | Entram com o schema GraphQL da F5 |
| Leitura do enunciado sobre GraphQL no agendamento | risco | Confirmar com o professor antes da Sprint 2 (herdado da Sprint 0) |
| PDFs das aulas em commits antigos da `main` | risco aceito | Histórico mantido por decisão do autor em 2026-12-18 |

## 7. Como conferir esta sprint

Gerar o par de chaves em `certs/` (README) e então:

```powershell
./mvnw -B -ntp verify
```

```powershell
docker compose up --build -d
```

Depois, seguir as seções 3 a 6 do [quickstart](../../specs/001-autenticacao/quickstart.md).
