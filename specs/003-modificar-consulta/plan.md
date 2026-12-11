# F3 — Plano de implementação

A especificação e o checklist estão completos. O ciclo de vida pertence ao mesmo agregado de F2. V3 separa a autoria do agendamento, o cancelamento e o ato clínico conforme ADR-006/010/011.

1. Aplicar as transições a partir de AGENDADA no serviço e conservar o autor original. Validar o horário resultante inclusive quando só o médico muda.
2. Usar a coluna de versão na escrita otimista. Cada alteração aceita, inclusive uma remarcação sem efeito nos campos, avança a versão e cria uma linha na outbox de F2.
3. Autorizar remarcação e cancelamento para profissionais e registro clínico para médico. Resolver o médico que assina pelo usuário autenticado.
4. Exercitar pelo GraphQL as transições, perfis, conflitos e ausência de efeitos em recusas. Testar edições concorrentes e retentativa da outbox.
