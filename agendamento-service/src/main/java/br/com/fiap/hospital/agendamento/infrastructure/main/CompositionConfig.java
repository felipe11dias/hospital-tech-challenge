package br.com.fiap.hospital.agendamento.infrastructure.main;

import org.springframework.context.annotation.Configuration;

/**
 * Ponto único de composição (Martin, Clean Architecture, cap. 26 — o componente Main).
 *
 * <p>Os casos de uso, gateways e controllers de adaptação não têm anotação de framework: é aqui
 * que eles ganham as suas dependências, a partir da Sprint 1 (F1) e da Sprint 2 (F2, F3).
 */
@Configuration(proxyBeanMethods = false)
public class CompositionConfig {
}
