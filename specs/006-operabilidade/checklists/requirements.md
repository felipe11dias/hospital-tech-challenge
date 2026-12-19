# Specification Quality Checklist: F6 — Operabilidade e entrega

**Purpose**: Validate specification completeness and quality before proceeding to planning
**Created**: 2026-12-16 · **Constituição**: 2.0.0
**Feature**: [spec.md](../spec.md)

## Content Quality

- [x] No implementation details (languages, frameworks, APIs)
- [x] Focused on user value and business needs
- [x] Written for non-technical stakeholders
- [x] All mandatory sections completed

## Requirement Completeness

- [x] No [NEEDS CLARIFICATION] markers remain
- [x] Requirements are testable and unambiguous
- [x] Success criteria are measurable
- [x] Success criteria are technology-agnostic (no implementation details)
- [x] All acceptance scenarios are defined
- [x] Edge cases are identified
- [x] Scope is clearly bounded
- [x] Dependencies and assumptions identified

## Traceability

- [x] Every requirement of the challenge statement covered by this feature maps to at least one FR
- [x] Every decision the spec relies on points to its ADR
- [x] Every lesson cited points to the e-book and page in `docs/referencias`

## Feature Readiness

- [x] All functional requirements have clear acceptance criteria
- [x] User scenarios cover primary flows
- [x] Feature meets measurable outcomes defined in Success Criteria
- [x] No implementation details leak into specification

## Notes

- Validado em 2026-12-16 contra a constituição 2.0.0, sem itens reprovados.
- Todo critério de aceite tem código (CA1, CA2, ...), que é o prefixo do nome do teste
  (`F<n>_CA<m>_descricaoCurta`, Princípio II).
- A linha "Serviço" no cabeçalho diz onde a funcionalidade vive; não é detalhe de implementação,
  é a fronteira do ADR-001.
- As seções "Rastreabilidade com o enunciado" e "Referências" ligam a spec ao enunciado, aos
  ADRs e às aulas; citar uma aula ou uma norma não prescreve implementação.
- FR-015 a FR-017: arquitetura verificada em build, documentação interativa da API REST e um documento de arquitetura por serviço.
- FR-013 separa segredos (proibidos em todo o histórico) de dado pessoal de quem entrega (proibido na versão entregue e nos commits desde 2026-12-18). Os e-books das aulas, com marca d'água pessoal, ficam fora do Git; os commits antigos que os trazem são a exceção registrada (auditoria da concepção, 5.1). Revalidado em 2026-12-18.
- FR-004 cobre as mensagens mortas dos dois canais: a fila das notificações e o tópico do histórico.
