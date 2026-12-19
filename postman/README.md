# Collection do Postman

Requisições para cada situação de cada endpoint disponível, com verificações automáticas, e um
print de cada resposta. A pasta é mantida a cada sprint
([ADR-017](../docs/adr/ADR-017-collection-e-prints-do-postman-ao-fim-de-cada-sprint.md)), e
cada situação também tem um teste automatizado no build
([ADR-016](../docs/adr/ADR-016-suite-de-testes-completa-ao-fim-de-cada-sprint.md)).

**Estado: Sprint 1.** 34 requisições e 122 verificações, todas verdes. Cobrem a emissão e a
verificação do token (F1) e o Actuator e a documentação dos três serviços. As consultas (F2 e
F3, Sprint 2) e o GraphQL do histórico (F5, Sprint 4) entram nas próximas sprints.

| Arquivo | Conteúdo |
| --- | --- |
| [`hospital.postman_collection.json`](hospital.postman_collection.json) | A collection (formato v2.1) |
| [`local.postman_environment.json`](local.postman_environment.json) | Endereços do compose, senhas de demonstração e as variáveis que a collection preenche |
| [`prints/`](prints/indice.md) | Um PNG por requisição, tirado da execução real ([índice](prints/indice.md)) |
| [`ferramentas/`](ferramentas/) | Execução pelo Newman, preparo dos cenários e geração dos prints |

## Usar no Postman

1. Suba o sistema (README, seção 3): par de chaves em `certs/` e `docker compose up --build -d`.
2. Importe os dois arquivos JSON (**Import** → arraste os arquivos) e escolha o ambiente
   **Hospital — local (docker compose)**.
3. Rode a pasta **0. Autenticação** primeiro: ela guarda os três tokens no ambiente
   (`tokenMedico`, `tokenEnfermeiro`, `tokenPaciente`). As outras pastas os usam.
4. Dois cenários pedem preparo, porque não se produzem pela API:
   - **49 e 53 (token expirado):** rode `sh postman/ferramentas/token-expirado.sh` e cole a
     saída na variável `tokenExpirado` do ambiente. O token é assinado com a sua chave local e
     vencido há uma hora.
   - **55 (dados inconsistentes):** rode `sh postman/ferramentas/dado-inconsistente.sh criar`
     antes e `... remover` depois. O script cria no banco local um usuário MEDICO vinculado a
     um cadastro de paciente.

O token "de outra chave" (48 e 52) já vem no ambiente. Ele foi assinado por uma chave
descartada logo depois e vale até 2100, então só a assinatura o recusa.

## Rodar tudo de uma vez

Pela linha de comando, com o Newman (a CLI oficial do Postman, baixada pelo `npx`):

```powershell
sh postman/ferramentas/executar.sh
```

O script gera o token expirado, prepara e remove o dado inconsistente, roda as 34 requisições e
grava o relatório em `postman/resultados/newman.json`, fora do Git porque contém tokens. Para
refazer os prints a partir desse relatório (exige o Edge ou o Chrome):

```powershell
python postman/ferramentas/gerar-prints.py
```

## O que cada pasta cobre

| Pasta | Requisições | Situações |
| --- | --- | --- |
| 0. Autenticação | 01 a 03 | Token de cada perfil: claims, validade de 1 hora, `pacienteId` só para a paciente (F1 CA1, CA2, CA5, CA6) |
| 1. Médico, 2. Enfermeiro, 3. Paciente | 11 a 32 | O token de cada perfil passa pela verificação do histórico (só chave pública, CA10) e do agendamento. As rotas ainda não existem, então a resposta é 404 |
| 4. Cenários negativos | 41 a 53 | Senha errada e usuário inexistente com a mesma resposta (CA3, CA4); sem credenciais; Bearer na rota do token; `GET` na rota do token (405); sem token, token adulterado, de outra chave e expirado nos dois serviços (CA7 a CA9) |
| 5. Dados inconsistentes | 55 | Usuário com cadastro de outro tipo que o do perfil: 500 `dados-inconsistentes` (FR-013) |
| 6. Operação (perfil local) | 61 a 71 | Health, info e prometheus dos três serviços; OpenAPI e Swagger UI do agendamento |

## Situações que ainda não se alcançam por HTTP

Estas situações estão provadas no build. Elas entram na collection quando houver rota para elas.

| Situação | Prova no build | Entra na collection |
| --- | --- | --- |
| Perfil sem permissão recebe 403 (CA11 a CA13) | `PermissoesTest`, `ProblemDetailAccessDeniedHandlerTest` | Sprint 2, com as rotas de consulta |
| Agendamento sem chave privada e histórico sem chave pública não sobem | `ContextoSemChavePrivadaIT`, `ContextoSemChavePublicaIT` | Não é resposta HTTP: o serviço nem sobe |
| Segundo perfil para o mesmo usuário recusado pelo banco (CA14) | `PerfilUnicoIT` | Não é resposta HTTP: restrição do banco |
| Fora do perfil `local`, o Actuator exige token | `AgendamentoServiceApplicationIT`, `HistoricoServiceApplicationIT` | Não se aplica: o compose usa o perfil `local` |
| GraphiQL do histórico | Desligado fora do perfil `local` (`HistoricoServiceApplicationIT`); no `local`, só aparece com um schema | Sprint 4, com o schema da F5 |
