# Edição e atendimento de consultas

PATCH altera médico ou horário. POST nos sub-recursos cancellation e encounter cancela ou registra o atendimento. Só DOCTOR pode preencher notes. O médico responsável pelo atendimento vem do uid autenticado.

## Arquitetura

O controlador REST valida o contrato e aplica as permissões da F1. AppointmentController compõe os casos de uso, o gateway, a unidade de trabalho e o presenter. Appointment e Encounter validam as regras sem Spring. A infraestrutura usa SQL parametrizado sob a transação do JpaTransactionManager.

A condição por id e versão no UPDATE protege contra concorrência. If-Match ausente resulta em 428, versão antiga em 412 e alteração de estado final em 422. Cada alteração aceita gera uma versão e um evento.

Os publicadores independentes são acionados após o commit. A cada cinco segundos cada canal retoma até 100 entregas, com bloqueio por linha e SKIP LOCKED. Uma versão posterior aguarda a anterior no mesmo canal. Uma retransmissão conserva o eventId.

## Verificação

Executar `./mvnw -pl scheduling-service verify` com Java 21 e Docker. Ver [critérios](spec.md), [roadmap](../../docs/roadmap.md) e [decisões](../../docs/adr/README.md), principalmente ADR-002, 005, 006, 009, 011, 013, 014 e 018.
