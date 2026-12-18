# ADR-003 — Arquitetura em camadas, com GraphQL, no serviço de histórico

- **Status**: Aceita
- **Data**: 2026-12-16
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** O histórico, que só lê, usa camadas `controller` → `service` → `repository`, sem as portas da Arquitetura Limpa; 14 regras ArchUnit provam isso em build.

## Contexto

O histórico não tem regra de negócio de escrita: ele recebe anúncios, guarda a última versão de
cada consulta e responde a consultas com filtro por período, paginação e autorização do
paciente. A complexidade dele está na **leitura** — no schema GraphQL, na resolução em lote
(N+1) e na regra "paciente só vê o próprio" —, não em invariantes de domínio.

Aplicar ali as quatro camadas da Arquitetura Limpa criaria entidade de domínio, gateway, data
source e presenter para uma cópia de leitura que não tem comportamento: indireção sem regra para
proteger. O projeto de referência da Fase 1,
[postech-restaurantes-app / fase-01 / camadas](https://github.com/felipe11dias/postech-restaurantes-app/tree/main/fase-01/camadas/restaurantes),
mostra o desenho adequado a esse perfil: arquitetura em camadas (`controller` → `service` →
`repository`), com as regras de camada verificadas por ArchUnit.

O estilo é a **arquitetura em camadas**, o mesmo do serviço de notificações (ADR-004), e não um
MVC com visões: o histórico não renderiza tela nenhuma — devolve JSON pelo GraphQL —, e "camadas"
descreve com precisão o que a referência e as regras ArchUnit impõem.

## Decisão

O `historico-service` é construído em **arquitetura em camadas**, com pacotes por papel técnico
e dependência sempre de cima para baixo:

| Camada | Pacotes | Papel |
| --- | --- | --- |
| Apresentação (entrada) | `controller`, `messaging` | Recebe a query GraphQL ou o anúncio, valida o formato e delega |
| Serviço | `service`, `mapper` | Regras de leitura, acesso do paciente, aplicação do anúncio, transação |
| Persistência | `repository`, `entity` | Spring Data JPA sobre o banco `historico` |
| Transversais | `dto`, `security`, `exception`, `config` | Contratos de entrada e saída, token, tradução de erro, configuração |

```
br.com.fiap.hospital.historico
├── controller   HistoricoGraphQlController (@QueryMapping, @BatchMapping) — fino: valida,
│                autoriza e delega; nunca acessa repository
├── messaging    ConsultaAnuncioListener (@KafkaListener, grupo historico-service) — fino: delega ao service
├── service      HistoricoService (consulta por período, paginação, acesso do paciente),
│                AtualizacaoHistoricoService (aplica o anúncio: upsert + descarte por versão)
├── mapper       HistoricoMapper (entity → dto), escrito à mão
├── repository   ConsultaHistoricoRepository, PacienteHistoricoRepository,
│                MedicoHistoricoRepository — interfaces Spring Data JPA
├── entity       ConsultaHistorico, PacienteHistorico, MedicoHistorico (@Entity)
├── dto          records de saída (ConsultaHistoricoDTO, PaginaHistoricoDTO, MedicoDTO)
│                e o contrato do anúncio (ConsultaAnuncio) — duplicado de propósito (Princípio IV)
├── security     SecurityConfig (Resource Server, só chave pública), AcessoPaciente
├── exception    GraphQlExceptionResolver (BAD_REQUEST, FORBIDDEN, NOT_FOUND)
└── config       GraphQlConfig (scalar DateTime), KafkaConfig (tópico compactado, DLT, retry)
```

O schema GraphQL (`schema.graphqls`) é o contrato da camada de apresentação; o `@Controller` do
Spring for GraphQL é o ponto de entrada dela.

Regras ArchUnit (`ArchitectureTest`, no molde das cinco regras da referência):

1. `layeredArchitecture()`: Controller e Messaging → Service → Repository; Controller e Messaging
   não são acessados por nenhuma camada; Service só por Controller e Messaging; Repository só por
   Service.
2. `controller` e `messaging` não dependem de `repository` nem de `entity`.
3. `entity` não depende de `dto`, `controller`, `messaging` nem `mapper`.
4. Classes de `repository` são interfaces.
5. `@Transactional` só em `service`.

## Alternativas consideradas

**Arquitetura Limpa também no histórico.** Recusada: o enunciado avalia "padrões de
modularização" e o projeto ganha mais mostrando a arquitetura certa para cada problema do que
repetindo a mesma em todos. No histórico, as quatro camadas não protegeriam regra nenhuma.

**MVC clássico com visões renderizadas no servidor.** Não se aplica: o serviço é uma API, sem
templates. O que restaria do MVC é exatamente a separação em camadas adotada aqui.

**Controller GraphQL acessando o repository direto** (sem `service`). Recusada: a regra de
acesso do paciente e o cálculo do período ficariam no controller, contrariando a boa prática
que a própria aula de GraphQL fixa para resolvers ("devem ser leves… a lógica de negócios mais
densa deve ser encapsulada em serviços", Fase 3, GraphQL, Aula 4, p. 5).

**MapStruct no `mapper`**, como na referência. Recusado neste serviço: são três mapeamentos
simples, e uma dependência com geração de código em tempo de compilação não se paga.

## Consequências

- O avaliador vê, lado a lado, as duas arquiteturas que o curso ensinou, cada uma onde faz
  sentido: Arquitetura Limpa nas regras (agendamento) e camadas na leitura (histórico) e no
  processamento de mensagens (notificações).
- Histórico e notificações seguem o mesmo estilo e o mesmo molde de regras ArchUnit; muda só a
  camada de entrada (GraphQL e fila no histórico; fila e relógio nas notificações).
- A entidade JPA e o DTO convivem no mesmo serviço; a regra "entidade nunca na borda" é
  garantida pela regra 2 do ArchUnit e pelo `mapper`.
- O `service` depende do Spring (`@Transactional`, `Pageable`) — aceito: é a característica do
  estilo, e não há regra de domínio a proteger.
- O documento [`docs/arquitetura/historico-camadas.md`](../arquitetura/historico-camadas.md)
  descreve cada camada e as regras que o build verifica.

## Referências

- Fase 1, Spring MVC: [Aula 4](../referencias/aulas/fase-1/02-spring-mvc-apis-restful/aula-04-desenvolvimento-de-apis-restful-com-spring-mvc.pdf) (p. 4: controller, service e repository)
- Fase 3, GraphQL: [Aula 4](../referencias/aulas/fase-3/02-construindo-aplicacoes-com-grpc-e-graphql/aula-04-construindo-apis-com-graphql.pdf) (p. 5: resolvers leves; p. 6: DataLoader)
- Fase 3, Mensageria: [Aula 3 — Kafka](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-03-produzindo-e-consumindo-mensagens-com-kafka.pdf) (p. 5–6)
- Projeto de referência: [`postech-restaurantes-app/fase-01/camadas`](../referencias/projetos/postech-restaurantes-app/fase-01/camadas/restaurantes/README.md).
- Fowler, *Patterns of Enterprise Application Architecture*, cap. 1 e *Service Layer*.
