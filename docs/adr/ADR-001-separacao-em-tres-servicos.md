# ADR-001 — Três serviços, com as responsabilidades que o enunciado separa

- **Status**: Aceita
- **Data**: 2026-12-16
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** Cada responsabilidade do enunciado é um serviço com o seu banco: agendamento escreve, notificações avisa, histórico responde; eles só se falam por eventos.

## Contexto

A seção 3 do enunciado, "Separação em mais de um serviço", atribui uma responsabilidade a cada
serviço:

| Serviço (enunciado) | Responsabilidade (enunciado) |
| --- | --- |
| Agendamento | "responsável pela criação e edição das consultas" |
| Notificações | "envia lembretes automáticos aos pacientes sobre consultas futuras" |
| Histórico (opcional) | "armazena o histórico de consultas e disponibiliza dados via GraphQL" |

É comum atender esse item separando só a implantação: três módulos com a mesma organização
interna, o mesmo estilo de API e a separação tratada como detalhe de deploy. Este projeto parte da
regra oposta: **a separação do enunciado é a espinha do projeto** e precisa aparecer em
responsabilidade, arquitetura interna, estilo de API, banco de dados, specs, roadmap e testes.

## Decisão

Três serviços, cada um com uma responsabilidade, e só ela:

| Serviço | Faz | Não faz | Banco | API | Arquitetura |
| --- | --- | --- | --- | --- | --- |
| `agendamento-service` | cria, remarca, cancela consultas; registra o atendimento clínico (ADR-011); é o dono dos usuários e emite o token (ADR-007); anuncia cada fato | não lista nem filtra histórico; não envia e-mail | PostgreSQL `agendamento` | REST (ADR-005) | Arquitetura Limpa (ADR-002) |
| `notificacao-service` | reage aos anúncios; confirma, avisa alteração e cancelamento; envia o lembrete 24 h antes | não expõe API de negócio; não pergunta nada ao agendamento | MongoDB `notificacao` (ADR-015) | nenhuma (só Actuator) | camadas (ADR-004) |
| `historico-service` | mantém a cópia de leitura alimentada pelos anúncios; responde às consultas do histórico | não escreve consulta; não conhece senha nem usuário | PostgreSQL `historico` | GraphQL (ADR-005) | camadas (ADR-003) |

Regras que decorrem da tabela e valem para todo o projeto:

- **Toda escrita de consulta acontece no agendamento**; toda leitura de histórico acontece no
  histórico. A única leitura que o agendamento oferece é a do próprio agregado
  (`GET /api/v1/consultas/{id}`), necessária para o cliente obter a versão antes de uma edição
  (ADR-005) — listas, filtros por período e "minhas consultas" são do histórico.
- **Os serviços só se falam por evento** (ADR-006). Nenhuma chamada síncrona entre eles, em
  nenhuma direção.
- **Cada serviço tem o seu banco** e nenhum tem a credencial do banco de outro (ADR-015).
- **Cada serviço tem a sua spec de entrada**: F2 e F3 são do agendamento, F4 do notificações, F5
  do histórico; F1 atravessa agendamento (emissor) e histórico (verificador); F6 é transversal.

## Alternativas consideradas

**Não implementar o histórico, que é opcional.** Recusada: o GraphQL do enunciado ficaria no
agendamento, que passaria a ler e escrever — o oposto da separação pedida, e um critério de
avaliação ("mais de um serviço") perdido.

**Um quarto serviço de autenticação.** Recusada: o enunciado lista três serviços; um servidor de
autorização dedicado acrescentaria um componente e um fluxo que nenhum requisito pede. Os
usuários e as senhas ficam no único serviço que precisa deles para escrever com autoria — o
agendamento — e os outros só verificam o token (ADR-007).

**Registro do atendimento clínico no histórico** (o médico "edita o histórico" no próprio
serviço de histórico). Considerada e recusada: transformaria o histórico em
um segundo escritor, com duas fontes de verdade para o status REALIZADA e a necessidade de um
evento de volta para o agendamento. Ver ADR-011.

## Consequências

- O avaliador encontra a separação do enunciado em todos os níveis: três módulos, três bancos,
  dois estilos de API, três arquiteturas internas e uma spec por responsabilidade.
- A consistência entre escrita e leitura é **eventual** (ADR-008): logo após agendar, o
  histórico pode levar instantes para mostrar a consulta. Isso é declarado no README e nas specs.
- O anúncio precisa carregar tudo o que os consumidores exibem (event-carried state transfer),
  porque nenhum deles pode perguntar de volta.
- Qualquer funcionalidade nova começa pela pergunta "de qual serviço ela é?"; a resposta tem de
  sair desta tabela, ou a tabela muda por um novo ADR.

## Referências

- Fase 3, Arquitetura Distribuída: [Aula 1](../referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-01-conceitos-basicos-de-arquitetura-distribuida.pdf) (p. 16: eventos e baixo acoplamento; p. 17: microsserviço com banco próprio; p. 19: isolamento de falhas)
- Fase 3, Mensageria: [Aula 1](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-01-fundamentos-de-mensageria.pdf) (p. 5–9)
- Fase 1, SOLID: [Aula 2 — Responsabilidade Única](../referencias/aulas/fase-1/04-principios-do-solid/aula-02-single-responsibility-principle.pdf)
- Richardson, *Microservices Patterns*, cap. 2 (decomposição por capacidade de negócio).
