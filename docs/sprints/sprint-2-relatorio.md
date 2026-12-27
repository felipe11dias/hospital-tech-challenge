# Sprint 2 — Agendamento REST

## Entrega

Médicos e enfermeiros podem criar, consultar, remarcar e cancelar consultas. Só o médico registra o atendimento. O paciente consulta o histórico na F5. O Swagger UI do perfil local documenta cinco operações de consulta e a emissão de token. Os exemplos executáveis ficam na [pasta 7 da collection](../../postman/README.md).

A camada REST usa as permissões da F1 e extrai a autoria do JWT. O controlador de adaptação compõe os casos de uso. O domínio mantém as regras de data, os limites de texto e as transições. A infraestrutura usa SQL parametrizado na transação gerida pelo Spring e pelo JpaTransactionManager.

## Contrato e decisões

- Em POST /api/v1/appointments, enviar patientId, doctorId, scheduledAt com fuso e, opcionalmente, reason de até 500 caracteres. O sucesso devolve 201, Location e ETag.
- GET por id devolve a versão atual. Copiar o ETag, incluindo aspas, para If-Match em cada edição. PATCH aceita doctorId e/ou scheduledAt. Uma edição sem versão recebe 428 e uma versão antiga recebe 412.
- POST no sub-recurso cancellation aceita um objeto vazio ou cancellationReason de até 500 caracteres. POST em encounter exige notes de 1 a 4000 caracteres, com algum conteúdo além de espaços. O limite restringe o tamanho do evento nos dois canais.
- O ADR-018 orienta os nomes em inglês. Para compatibilidade, o servidor também aceita os sufixos cancelamento e atendimento e o campo motivo do exemplo anterior do roadmap.
- A V2 protege a agenda com índice único parcial. Cancelar libera o horário. A atualização por id e versão impede perda de edição. O autor do atendimento vem do cadastro médico associado ao uid, mesmo se o médico inicialmente agendado for outro.
- A V3 garante um evento por consulta e versão. A publicação ocorre após o commit, com retomada a cada cinco segundos, até 100 entregas por canal. O bloqueio FOR UPDATE SKIP LOCKED evita que trabalhadores concorrentes reservem a mesma entrega. Versões da mesma consulta respeitam a ordem por canal. Uma falha entre confirmação e gravação pode provocar reentrega com o mesmo eventId, conforme ADR-010.

## Verificação

O [build da implementação](https://github.com/felipe11dias/hospital-tech-challenge/actions/runs/52159786115) executou 229 testes sem falhas ou omissões. Foram 187 no agendamento, 27 no histórico e 15 nas notificações.

- AppointmentIT cobre F2_CA1 a F2_CA15, F3_CA1 a F3_CA17, concorrência de criação e as seis operações do OpenAPI.
- BrokerDeliveryIT cria os destinos de teste e confirma o mesmo conteúdo nos dois brokers. AnnouncementPublisherKafkaTest confere a chave e os cabeçalhos.
- O Newman executou 28 requisições e 74 verificações contra o agendamento local com PostgreSQL 16. Os [prints](../../postman/prints/index.md) indicam as evidências atualizadas. A execução conjunta dos três serviços via Compose não foi repetida nesta máquina sem Docker.

## Pendências

Confirmar com o professor a interpretação dos ADRs 005 e 006. O agendamento declara a exchange. As filas de notificação e o tópico do histórico pertencem aos consumidores das Sprints 3 e 4. Enquanto não existirem destinos, as entregas ficam pendentes. A confirmação da publicação em teste não implica que o e-mail ou a projeção de histórico já existam.
