# Criação e leitura de consultas

POST /api/v1/appointments cria a versão 1 e retorna Location e ETag. GET /api/v1/appointments/{id} devolve a versão atual. Ambos exigem DOCTOR ou NURSE.

## Arquitetura

O controlador REST valida o contrato e aplica as permissões da F1. AppointmentController compõe os casos de uso, o gateway, a unidade de trabalho e o presenter. Appointment e Encounter validam as regras sem Spring. A infraestrutura usa SQL parametrizado sob a transação do JpaTransactionManager.

Na V2 o índice parcial garante exclusividade por médico e instante, inclusive entre requisições concorrentes. A violação desse índice resulta em 409. A V3 grava a fotografia JSON e as duas entregas na transação da consulta.

Os publicadores independentes são acionados após o commit. A cada cinco segundos cada canal retoma até 100 entregas, com bloqueio por linha e SKIP LOCKED. Uma versão posterior aguarda a anterior no mesmo canal. Uma retransmissão conserva o eventId.

## Verificação

Executar `./mvnw -pl scheduling-service verify` com Java 21 e Docker. Ver [critérios](spec.md), [roadmap](../../docs/roadmap.md) e [decisões](../../docs/adr/README.md), principalmente ADR-002, 005, 006, 009, 011, 013, 014 e 018.
