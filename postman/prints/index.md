# Prints da collection

Os cenários 01 a 03, 12, 22, 32 e 72 a 93 foram executados no agendamento em 27/12/2026 com Newman. Os demais preservam a execução da Sprint 1 de 20/12/2026. Um print por requisição, com o resultado das verificações automáticas.

| Print | Pasta | Cenário | Status | Verificações |
| --- | --- | --- | --- | --- |
| [01-token-do-medico.png](01-token-do-medico.png) | 0. Autenticação | 01 · Token do médico — 200 | 200 | 6/6 |
| [02-token-da-enfermeira.png](02-token-da-enfermeira.png) | 0. Autenticação | 02 · Token da enfermeira — 200 | 200 | 6/6 |
| [03-token-da-paciente.png](03-token-da-paciente.png) | 0. Autenticação | 03 · Token da paciente — 200 | 200 | 6/6 |
| [11-historico-aceita-o-token-do-medico.png](11-historico-aceita-o-token-do-medico.png) | 1. Médico | 11 · Histórico aceita o token do médico — 404 até a F5 | 404 | 2/2 |
| [12-consulta-inexistente-para-medico.png](12-consulta-inexistente-para-medico.png) | 1. Médico | 12 · Consulta inexistente para médico — 404 | 404 | 4/4 |
| [21-historico-aceita-o-token-da-enfermeira.png](21-historico-aceita-o-token-da-enfermeira.png) | 2. Enfermeiro | 21 · Histórico aceita o token da enfermeira — 404 até a F5 | 404 | 2/2 |
| [22-consulta-inexistente-para-enfermeira.png](22-consulta-inexistente-para-enfermeira.png) | 2. Enfermeiro | 22 · Consulta inexistente para enfermeira — 404 | 404 | 4/4 |
| [31-historico-aceita-o-token-da-paciente.png](31-historico-aceita-o-token-da-paciente.png) | 3. Paciente | 31 · Histórico aceita o token da paciente — 404 até a F5 | 404 | 2/2 |
| [32-paciente-sem-acesso-ao-agendamento.png](32-paciente-sem-acesso-ao-agendamento.png) | 3. Paciente | 32 · Paciente sem acesso ao agendamento — 403 | 403 | 2/2 |
| [41-token-com-senha-errada.png](41-token-com-senha-errada.png) | 4. Cenários negativos | 41 · Token com senha errada — 401 | 401 | 5/5 |
| [42-token-de-usuario-inexistente.png](42-token-de-usuario-inexistente.png) | 4. Cenários negativos | 42 · Token de usuário inexistente — 401 igual ao 41 | 401 | 6/6 |
| [43-token-sem-credenciais.png](43-token-sem-credenciais.png) | 4. Cenários negativos | 43 · Token sem credenciais — 401 | 401 | 5/5 |
| [44-token-pedido-com-bearer.png](44-token-pedido-com-bearer.png) | 4. Cenários negativos | 44 · Token pedido com Bearer — 401 | 401 | 5/5 |
| [45-get-na-rota-do-token.png](45-get-na-rota-do-token.png) | 4. Cenários negativos | 45 · GET na rota do token — 405 | 405 | 5/5 |
| [46-agendamento-sem-token.png](46-agendamento-sem-token.png) | 4. Cenários negativos | 46 · Agendamento sem token — 401 | 401 | 5/5 |
| [47-agendamento-com-token-adulterado.png](47-agendamento-com-token-adulterado.png) | 4. Cenários negativos | 47 · Agendamento com token adulterado — 401 | 401 | 5/5 |
| [48-agendamento-com-token-de-outra-chave.png](48-agendamento-com-token-de-outra-chave.png) | 4. Cenários negativos | 48 · Agendamento com token de outra chave — 401 | 401 | 5/5 |
| [49-agendamento-com-token-expirado.png](49-agendamento-com-token-expirado.png) | 4. Cenários negativos | 49 · Agendamento com token expirado — 401 | 401 | 5/5 |
| [50-historico-sem-token.png](50-historico-sem-token.png) | 4. Cenários negativos | 50 · Histórico sem token — 401 | 401 | 5/5 |
| [51-historico-com-token-adulterado.png](51-historico-com-token-adulterado.png) | 4. Cenários negativos | 51 · Histórico com token adulterado — 401 | 401 | 5/5 |
| [52-historico-com-token-de-outra-chave.png](52-historico-com-token-de-outra-chave.png) | 4. Cenários negativos | 52 · Histórico com token de outra chave — 401 | 401 | 5/5 |
| [53-historico-com-token-expirado.png](53-historico-com-token-expirado.png) | 4. Cenários negativos | 53 · Histórico com token expirado — 401 | 401 | 5/5 |
| [55-token-de-usuario-com-cadastro-de-outro-tipo.png](55-token-de-usuario-com-cadastro-de-outro-tipo.png) | 5. Dados inconsistentes (exige preparo) | 55 · Token de usuário com cadastro de outro tipo — 500 | 500 | 5/5 |
| [61-agendamento-health.png](61-agendamento-health.png) | 6. Operação (perfil local) | 61 · Agendamento health — 200 | 200 | 2/2 |
| [62-agendamento-info.png](62-agendamento-info.png) | 6. Operação (perfil local) | 62 · Agendamento info — 200 | 200 | 1/1 |
| [63-agendamento-prometheus.png](63-agendamento-prometheus.png) | 6. Operação (perfil local) | 63 · Agendamento prometheus — 200 | 200 | 1/1 |
| [64-agendamento-openapi.png](64-agendamento-openapi.png) | 6. Operação (perfil local) | 64 · Agendamento OpenAPI — 200 | 200 | 2/2 |
| [65-agendamento-swagger-ui.png](65-agendamento-swagger-ui.png) | 6. Operação (perfil local) | 65 · Agendamento Swagger UI — 200 | 200 | 1/1 |
| [66-notificacoes-health.png](66-notificacoes-health.png) | 6. Operação (perfil local) | 66 · Notificações health — 200 | 200 | 2/2 |
| [67-notificacoes-info.png](67-notificacoes-info.png) | 6. Operação (perfil local) | 67 · Notificações info — 200 | 200 | 1/1 |
| [68-notificacoes-prometheus.png](68-notificacoes-prometheus.png) | 6. Operação (perfil local) | 68 · Notificações prometheus — 200 | 200 | 1/1 |
| [69-historico-health.png](69-historico-health.png) | 6. Operação (perfil local) | 69 · Histórico health — 200 | 200 | 2/2 |
| [70-historico-info.png](70-historico-info.png) | 6. Operação (perfil local) | 70 · Histórico info — 200 | 200 | 1/1 |
| [71-historico-prometheus.png](71-historico-prometheus.png) | 6. Operação (perfil local) | 71 · Histórico prometheus — 200 | 200 | 1/1 |
| [72-enfermeira-agenda.png](72-enfermeira-agenda.png) | 7. Agendamento REST | 72 · Enfermeira agenda — 201 | 201 | 3/3 |
| [73-medico-consulta.png](73-medico-consulta.png) | 7. Agendamento REST | 73 · Médico consulta — 200 | 200 | 2/2 |
| [74-horario-ocupado.png](74-horario-ocupado.png) | 7. Agendamento REST | 74 · Horário ocupado — 409 | 409 | 2/2 |
| [75-paciente-nao-agenda.png](75-paciente-nao-agenda.png) | 7. Agendamento REST | 75 · Paciente não agenda — 403 | 403 | 2/2 |
| [76-data-passada.png](76-data-passada.png) | 7. Agendamento REST | 76 · Data passada — 400 | 400 | 2/2 |
| [77-sem-versao.png](77-sem-versao.png) | 7. Agendamento REST | 77 · Sem versão — 428 | 428 | 2/2 |
| [78-enfermeira-remarca.png](78-enfermeira-remarca.png) | 7. Agendamento REST | 78 · Enfermeira remarca — 200 | 200 | 2/2 |
| [79-versao-anterior.png](79-versao-anterior.png) | 7. Agendamento REST | 79 · Versão anterior — 412 | 412 | 2/2 |
| [80-enfermeira-nao-registra-atendimento.png](80-enfermeira-nao-registra-atendimento.png) | 7. Agendamento REST | 80 · Enfermeira não registra atendimento — 403 | 403 | 2/2 |
| [81-paciente-nao-cancela.png](81-paciente-nao-cancela.png) | 7. Agendamento REST | 81 · Paciente não cancela — 403 | 403 | 2/2 |
| [82-enfermeira-cancela.png](82-enfermeira-cancela.png) | 7. Agendamento REST | 82 · Enfermeira cancela — 200 | 200 | 2/2 |
| [83-consulta-cancelada.png](83-consulta-cancelada.png) | 7. Agendamento REST | 83 · Consulta cancelada — 422 | 422 | 2/2 |
| [84-medico-reutiliza-horario.png](84-medico-reutiliza-horario.png) | 7. Agendamento REST | 84 · Médico reutiliza horário — 201 | 201 | 3/3 |
| [85-observacao-em-branco.png](85-observacao-em-branco.png) | 7. Agendamento REST | 85 · Observação em branco — 400 | 400 | 2/2 |
| [86-medico-registra-atendimento.png](86-medico-registra-atendimento.png) | 7. Agendamento REST | 86 · Médico registra atendimento — 200 | 200 | 2/2 |
| [87-consulta-realizada.png](87-consulta-realizada.png) | 7. Agendamento REST | 87 · Consulta realizada — 422 | 422 | 2/2 |
| [88-paciente-nao-remarca.png](88-paciente-nao-remarca.png) | 7. Agendamento REST | 88 · Paciente não remarca — 403 | 403 | 2/2 |
| [89-paciente-nao-registra-atendimento.png](89-paciente-nao-registra-atendimento.png) | 7. Agendamento REST | 89 · Paciente não registra atendimento — 403 | 403 | 2/2 |
| [90-sem-autenticacao.png](90-sem-autenticacao.png) | 7. Agendamento REST | 90 · Sem autenticação — 401 | 401 | 2/2 |
| [91-paciente-inexistente.png](91-paciente-inexistente.png) | 7. Agendamento REST | 91 · Paciente inexistente — 404 | 404 | 2/2 |
| [92-medico-inexistente.png](92-medico-inexistente.png) | 7. Agendamento REST | 92 · Médico inexistente — 404 | 404 | 2/2 |
| [93-motivo-longo.png](93-motivo-longo.png) | 7. Agendamento REST | 93 · Motivo longo — 400 | 400 | 2/2 |
