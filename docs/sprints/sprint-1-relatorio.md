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
| Fechamento | T052–T056 | Ensaio do quickstart, documentos, análise de consistência e README | `cbbf90a` |
| Validação de ponta a ponta | — | Collection do Postman com 34 requisições e os prints, correção do 405 e do 404, testes do perfil `local` e os ADR-016 e ADR-017 ([seção 8](#8-validação-de-ponta-a-ponta)) | branch `feature/sprint-1-validacao-e-collection` |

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
| Cada situação com teste automatizado ([ADR-016](../adr/ADR-016-suite-de-testes-completa-ao-fim-de-cada-sprint.md)) | [matriz de situações](#82-matriz-de-situações) | 38 situações, todas com teste; 124 + 27 + 15 testes verdes |
| Collection e prints em dia ([ADR-017](../adr/ADR-017-collection-e-prints-do-postman-ao-fim-de-cada-sprint.md)) | `postman/ferramentas/executar.sh`, duas vezes seguidas | 34 requisições, 122 verificações, 0 falhas nas duas execuções; 34 prints |

## 5. Decisões tomadas durante a sprint

Nenhuma decisão de implementação pediu ADR novo: todas detalham o ADR-007 e o ADR-013. Os ADR-016 e
ADR-017 vieram depois, da validação de ponta a ponta, e mudam o fechamento das próximas sprints
([seção 8](#8-validação-de-ponta-a-ponta)).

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

- **Outro método na rota do token.** A cadeia Basic negava tudo que não fosse POST, e um `GET`
  com credenciais válidas recebia 403 "O seu perfil não permite esta operação". Agora outro método
  segue até o MVC, que responde 405 com `Allow: POST`. A rota não tem handler para outros métodos,
  então nada fica exposto.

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

Depois, seguir as seções 3 a 6 do [quickstart](../../specs/001-autenticacao/quickstart.md), ou
rodar a collection inteira (roteiro em [`postman/README.md`](../../postman/README.md)):

```powershell
sh postman/ferramentas/executar.sh
```

## 8. Validação de ponta a ponta

Feita em 2026-12-19, depois do merge do fechamento. O objetivo era testar no ambiente real tudo o
que existe e comparar com o enunciado; a comparação está em
[aderência ao enunciado](../auditoria/aderencia-ao-enunciado.md). Para isso, a collection do
Postman, prevista para a Sprint 6, foi antecipada.

### 8.1 O que a validação encontrou

| Achado | Antes | Depois | Teste que passou a provar |
| --- | --- | --- | --- |
| `GET` na rota do token | 403 `acesso-negado`, "O seu perfil não permite esta operação" | 405 `metodo-nao-permitido`, `Allow: POST` | `AuthTokenIT.outroMetodoNaRotaDoTokenRecebe405ComAllowPost` |
| Rota inexistente com token válido | 404 com "No static resource …", sem `type` | 404 `nao-encontrado`, em português | `AgendamentoServiceApplicationIT.aceitaTokenValidoERespondeRotaInexistenteComProblemDetail` |
| Rotas abertas no perfil `local` | sem teste | provadas nos três serviços | `RotasPublicasDoPerfilLocalIT` (agendamento e histórico), `ActuatorDoPerfilLocalIT` (notificações) |
| Teste do health dependia do ambiente | o teste novo do perfil `local` esperava `UP`, que só sai com o RabbitMQ de pé; passou na máquina com o compose ligado e falhou no CI | prova que o health abre sem token e que `/actuator/health/db` está `UP`; o build passa com o compose parado | o mesmo `RotasPublicasDoPerfilLocalIT`, nos dois serviços |

Desde então, o build local que fecha a sprint roda com o compose parado, como no CI, para não
confundir o ambiente da máquina com o do teste.

A falta de teste para situações como essas, que nenhum critério de aceite enumera, levou ao
[ADR-016](../adr/ADR-016-suite-de-testes-completa-ao-fim-de-cada-sprint.md). Manter a collection
e os prints em dia a cada sprint é o
[ADR-017](../adr/ADR-017-collection-e-prints-do-postman-ao-fim-de-cada-sprint.md).

### 8.2 Matriz de situações

Cada situação possível do que a Sprint 1 entregou, o teste automatizado que a prova e o print da
collection, quando ela se alcança por HTTP.

| # | Situação | Teste automatizado (camada) | Print |
| --- | --- | --- | --- |
| 1 | Médico recebe token com perfil, `uid` e validade de 1 hora | `AuthTokenIT.F1_CA1_…` (HTTP); `EmitirTokenUseCaseTest.F1_CA1_…` (application) | [01](../../postman/prints/01-token-do-medico.png) |
| 2 | Enfermeira recebe token com o perfil ENFERMEIRO | `AuthTokenIT.F1_CA2_…` | [02](../../postman/prints/02-token-da-enfermeira.png) |
| 3 | Paciente recebe token com `pacienteId` | `AuthTokenIT.F1_CA5_…`; `TokenGatewayTest.F1_CA5_…` (adapter) | [03](../../postman/prints/03-token-da-paciente.png) |
| 4 | Médico e enfermeira não recebem `pacienteId` | `AuthTokenIT.F1_CA6_…`; `TokenGatewayTest.F1_CA6_…`; `UsuarioTest.identificacaoDePaciente…` (domain) | [01](../../postman/prints/01-token-do-medico.png) |
| 5 | Claims do contrato; `roles` sem prefixo `ROLE_` | `TokenGatewayTest.montaOsClaimsDoContrato`, `rolesNuncaLevaOPrefixo` | [01](../../postman/prints/01-token-do-medico.png) |
| 6 | Senha errada: 401 sem token | `AuthTokenIT.F1_CA3_…` | [41](../../postman/prints/41-token-com-senha-errada.png) |
| 7 | Usuário inexistente: a mesma resposta da senha errada | `AuthTokenIT.F1_CA4_…`; `CarregarCredencialUseCaseTest.loginInexistenteDevolveVazio` | [42](../../postman/prints/42-token-de-usuario-inexistente.png) |
| 8 | Pedido de token sem credenciais | `AuthTokenIT.semCabecalhoBasicRecebeAMesmaResposta` | [43](../../postman/prints/43-token-sem-credenciais.png) |
| 9 | Token não serve para pedir outro token | `AuthTokenIT.tokenNaoServeParaPedirOutroToken` | [44](../../postman/prints/44-token-pedido-com-bearer.png) |
| 10 | Outro método na rota do token: 405 | `AuthTokenIT.outroMetodoNaRotaDoTokenRecebe405ComAllowPost` | [45](../../postman/prints/45-get-na-rota-do-token.png) |
| 11 | Cadastro de outro tipo que o do perfil: 500 `dados-inconsistentes` | `AuthTokenIT.pacienteSemCadastroDePacienteRecebe500DadosInconsistentes`; `EmitirTokenUseCaseTest` (dois casos); `UsuarioTest` (quatro casos) | [55](../../postman/prints/55-token-de-usuario-com-cadastro-de-outro-tipo.png) |
| 12 | Login em branco não consulta o banco | `CarregarCredencialUseCaseTest.loginEmBrancoDevolveVazioSemConsultar` | — (o Basic exige login) |
| 13 | Senha acima de 72 bytes não vira hash | `PasswordEncoderConfigTest.recusarSenhaAcimaDeSetentaEDoisBytes`, `aceitarSenhaDeAteSetentaEDoisBytes` | — (não há cadastro pela API) |
| 14 | Senha de demonstração confere com o hash da `V1` | `PasswordEncoderConfigTest.conferirASenhaDeDemonstracaoContraOHashDaMigracao` | [01](../../postman/prints/01-token-do-medico.png) a [03](../../postman/prints/03-token-da-paciente.png) |
| 15 | Agendamento sem token: 401 Bearer | `ProtecaoDasRotasIT.F1_CA7_…`; `AgendamentoServiceApplicationIT.recusaRequisicaoSemTokenComProblemDetail` | [46](../../postman/prints/46-agendamento-sem-token.png) |
| 16 | Agendamento com token adulterado ou de outra chave: 401 | `ProtecaoDasRotasIT.F1_CA9_…` | [47](../../postman/prints/47-agendamento-com-token-adulterado.png), [48](../../postman/prints/48-agendamento-com-token-de-outra-chave.png) |
| 17 | Agendamento com token expirado: 401 | `ProtecaoDasRotasIT.F1_CA8_…` | [49](../../postman/prints/49-agendamento-com-token-expirado.png) |
| 18 | A recusa não diz o motivo | `ProtecaoDasRotasIT.aRecusaNaoDizOMotivo` | [46](../../postman/prints/46-agendamento-sem-token.png) a [49](../../postman/prints/49-agendamento-com-token-expirado.png) |
| 19 | Token válido passa pela cadeia JWT do agendamento | `ProtecaoDasRotasIT.tokenValidoPassaDoFiltro` | [12](../../postman/prints/12-agendamento-aceita-o-token-do-medico.png), [22](../../postman/prints/22-agendamento-aceita-o-token-da-enfermeira.png), [32](../../postman/prints/32-agendamento-aceita-o-token-da-paciente.png) |
| 20 | Rota inexistente: 404 `nao-encontrado` | `AgendamentoServiceApplicationIT.aceitaTokenValidoERespondeRotaInexistenteComProblemDetail` | [12](../../postman/prints/12-agendamento-aceita-o-token-do-medico.png) |
| 21 | Histórico sem token, com token adulterado, de outra chave ou expirado: 401 | `VerificacaoDoTokenIT.F1_CA7_…`, `F1_CA8_…`, `F1_CA9_…` | [50](../../postman/prints/50-historico-sem-token.png) a [53](../../postman/prints/53-historico-com-token-expirado.png) |
| 22 | Histórico aceita o token sem cadastro de usuários | `VerificacaoDoTokenIT.F1_CA10_…`; regra `historico_nao_conhece_usuarios` | [11](../../postman/prints/11-historico-aceita-o-token-do-medico.png), [21](../../postman/prints/21-historico-aceita-o-token-da-enfermeira.png), [31](../../postman/prints/31-historico-aceita-o-token-da-paciente.png) |
| 23 | Paciente não pode agendar: 403, não 401 | `PermissoesTest.F1_CA11_…`; `ProblemDetailAccessDeniedHandlerTest` | — (rota na Sprint 2) |
| 24 | Enfermeira não registra atendimento; médico registra | `PermissoesTest.F1_CA12_…`, `F1_CA13_…` | — (rota na Sprint 2) |
| 25 | Token sem `roles` não passa em nenhuma operação | `PermissoesTest.tokenSemRolesNaoPassaEmNenhumaOperacao` | — (rota na Sprint 2) |
| 26 | Banco recusa segundo perfil para o mesmo usuário | `PerfilUnicoIT.F1_CA14_…` | — (restrição do banco) |
| 27 | Banco recusa usuário sem cadastro, com dois cadastros ou dois usuários no mesmo cadastro | `IdentidadeSchemaIT` (três casos) | — (restrição do banco) |
| 28 | Banco recusa perfil fora do domínio | `IdentidadeSchemaIT.perfilForaDoDominioERecusado` | — (restrição do banco) |
| 29 | Todo hash gravado é BCrypt; um usuário por perfil na carga | `IdentidadeSchemaIT.todoHashDeSenhaGravadoEBCrypt`, `cargaDeDemonstracaoTemUmUsuarioPorPerfil` | — (dado do banco) |
| 30 | Invariantes do usuário: login, perfil, hash e um só cadastro de pessoa | `UsuarioTest` (oito casos) | — (domínio) |
| 31 | Leitura do usuário com perfil e vínculo pela persistência | `UsuarioDataSourceJpaIT`; `UsuarioGatewayTest` | [01](../../postman/prints/01-token-do-medico.png) a [03](../../postman/prints/03-token-da-paciente.png) |
| 32 | Chave privada ausente, pasta no lugar dela ou fora do PKCS#8: o agendamento não sobe | `ContextoSemChavePrivadaIT`; `ChavesRsaTest` | — (o serviço nem sobe) |
| 33 | Chave pública ausente, pasta no lugar dela ou fora do formato: o histórico não sobe | `ContextoSemChavePublicaIT` | — (o serviço nem sobe) |
| 34 | Fora do perfil `local`, o Actuator exige token e o GraphiQL fica desligado | `AgendamentoServiceApplicationIT.actuatorExigeTokenForaDoPerfilLocal`; `HistoricoServiceApplicationIT` (dois casos) | — (o compose usa o perfil `local`) |
| 35 | No perfil `local`, health, info, prometheus, OpenAPI e Swagger UI do agendamento abrem sem token, e a API não | `RotasPublicasDoPerfilLocalIT` (agendamento) | [61](../../postman/prints/61-agendamento-health.png) a [65](../../postman/prints/65-agendamento-swagger-ui.png) |
| 36 | No perfil `local`, o Actuator do histórico abre sem token, e o GraphQL não | `RotasPublicasDoPerfilLocalIT` (histórico) | [69](../../postman/prints/69-historico-health.png) a [71](../../postman/prints/71-historico-prometheus.png) |
| 37 | Notificações: Actuator com MongoDB, liveness, info e prometheus | `ActuatorDoPerfilLocalIT`; `NotificacaoServiceApplicationIT` | [66](../../postman/prints/66-notificacoes-health.png) a [68](../../postman/prints/68-notificacoes-prometheus.png) |
| 38 | Arquitetura de cada serviço | 57 regras ArchUnit (agendamento 30, histórico 15, notificações 12) | — (build) |

**Totais.** Agendamento: 124 testes. Histórico: 27. Notificações: 15. São 166 testes no total,
contra 157 no fechamento.

### 8.3 Collection e prints

As [34 requisições](../../postman/README.md) cobrem as situações 1 a 22 e 35 a 37. Elas rodaram
pelo Newman duas vezes seguidas, com 122 verificações e nenhuma falha. Os
[34 prints](../../postman/prints/indice.md) saíram da última execução.
