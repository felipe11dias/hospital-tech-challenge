/**
 * Entidades de domínio, em subpacotes por agregado (user, appointment, person). Construtor
 * privado e duas fábricas: {@code create(...)} para o novo, sem id, e {@code restore(...)} para o
 * que já existe, com id e auditoria; as duas passam pela mesma validação, feita pelos setters, que
 * revalidam a cada alteração. As invariantes usam o {@code Guard} e violam com
 * {@code InvariantViolationException}. Acessores {@code getX()}, sem {@code equals} por id e sem
 * biblioteca (Aula 03; padrão das entidades do projeto de referência da Fase 2). Ver
 * docs/arquitetura/agendamento-arquitetura-limpa.md.
 */
package br.com.fiap.hospital.scheduling.domain.entity;
