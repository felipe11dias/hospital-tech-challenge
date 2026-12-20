# Quickstart — validar a F1 de ponta a ponta

**Plano**: [plan.md](plan.md) · Guia de validação, não de implementação: diz o que rodar e o que
esperar. Contratos em [contracts/](contracts/); dados de demonstração em
[data-model.md](data-model.md#carga-de-demonstração) e senhas em
[research R14](research.md#r14--carga-de-demonstração).

## Pré-requisitos

- Docker em execução, JDK 21 e OpenSSL.
- Portas livres: 8081, 8082, 8083 e as da infraestrutura (5433, 5435, 27017, 9092, 5672,
  15672, 8025, 8090).

## 1. Gerar o par de chaves (único passo manual, Princípio VII)

Para usar um par guardado em outro lugar sem tocar em `certs/`, aponte `JWT_PRIVATE_KEY_FILE` e
`JWT_PUBLIC_KEY_FILE` para os arquivos antes do `docker compose up` (`.env.example`).

```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out certs/private.pem
openssl rsa -in certs/private.pem -pubout -out certs/public.pem
```

`genpkey` grava em PKCS#8 (`-----BEGIN PRIVATE KEY-----`), o formato que o agendamento lê.
`certs/*` está no `.gitignore`.

## 2. Subir tudo

```bash
docker compose up --build -d
docker compose ps
```

Esperado: os três serviços `running` e a infraestrutura `healthy`. Cada serviço responde
`"status":"UP"` em `/actuator/health`, junto com o estado de cada componente (o compose usa o
perfil `local`, que libera o Actuator e mostra os detalhes).

```bash
curl -s localhost:8081/actuator/health
curl -s localhost:8082/actuator/health
curl -s localhost:8083/actuator/health
```

## 3. Obter um token por perfil

```bash
curl -s -X POST -u dr.house:<senha> localhost:8081/api/v1/auth/token
curl -s -X POST -u enf.ana:<senha> localhost:8081/api/v1/auth/token
curl -s -X POST -u paciente.maria:<senha> localhost:8081/api/v1/auth/token
```

| Verificação | Esperado | Critério |
| --- | --- | --- |
| Status e corpo | `200`, `token`, `type: Bearer`, `expiresAt` uma hora à frente | CA1, CA2 |
| Payload do token (decodificar a parte do meio em base64url) | `roles` com o perfil; `uid`; `exp - iat = 3600` | CA1, CA2 |
| Token da `paciente.maria` | `patientId = a1000000-0000-4000-8000-000000000001` | CA5 |
| Token do `dr.house` | sem `patientId` | CA6 |

## 4. Credenciais erradas

```bash
curl -si -X POST -u dr.house:wrong-password localhost:8081/api/v1/auth/token
curl -si -X POST -u nobody:wrong-password localhost:8081/api/v1/auth/token
```

Esperado: as duas respostas iguais — `401`, `WWW-Authenticate: Basic realm="scheduling"` e o
mesmo `ProblemDetail` (CA3, CA4).

## 5. O token nos dois serviços

Com `TOKEN` de um usuário qualquer:

```bash
curl -si -X POST localhost:8083/graphql                                    # 401 (CA7)
curl -si -X POST -H "Authorization: Bearer $TOKEN" localhost:8083/graphql  # nem 401 nem 403 (CA10)
curl -si -X POST -H "Authorization: Bearer ${TOKEN}x" localhost:8083/graphql  # 401 (CA9)
curl -si localhost:8081/api/v1/appointments/qualquer                          # 401 (CA7)
```

Até a F5, `/graphql` não tem handler: com token válido a resposta é `404`, o que prova que a
autenticação passou (research R12). Token expirado (CA8) e de outra chave (CA9) são provados
nos testes automatizados, que controlam o relógio e geram outro par.

## 6. Arranque sem chave

```bash
docker compose stop agendamento
docker compose run --rm -e JWT_PRIVATE_KEY=file:/nao/existe agendamento
```

Esperado: o agendamento não sobe e o log diz que a chave privada não foi encontrada (edge case
da spec). O mesmo vale para o histórico sem a chave pública.

## 7. Testes automatizados

```bash
./mvnw -B -ntp verify
```

Esperado: `BUILD SUCCESS`, com os testes `F1_CA1` a `F1_CA14`, as regras ArchUnit (30 no
agendamento, 15 no histórico, 12 nas notificações) e os testes de contexto. Os testes de
integração usam Testcontainers e precisam do Docker.
