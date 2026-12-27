/**
 * Exceções de negócio, todas filhas de {@link br.com.fiap.hospital.scheduling.domain.exception.DomainException}
 * (regra violada, dado inconsistente, recurso não encontrado, conflito de agenda e de versão), e a
 * {@link br.com.fiap.hospital.scheduling.domain.exception.InvariantViolationException}, que o
 * {@code Guard} lança quando uma invariante de entidade ou de objeto de valor é violada.
 */
package br.com.fiap.hospital.scheduling.domain.exception;
