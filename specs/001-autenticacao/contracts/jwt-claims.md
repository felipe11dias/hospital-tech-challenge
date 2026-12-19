# Contrato do token e das respostas de segurança — F1

Fonte: [ADR-007](../../../docs/adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md). Emissor:
`agendamento-service`. Verificadores: `agendamento-service` (com a pública derivada da
privada) e `historico-service` (só com a pública). Normas: RFC 7519, 7515, 7518.

## Cabeçalho

| Campo | Valor |
| --- | --- |
| `alg` | `RS256` |
| `typ` | `JWT` |

## Claims

| Claim | Tipo | Conteúdo | Requisito |
| --- | --- | --- | --- |
| `sub` | string | login do usuário | FR-004 |
| `uid` | string (UUID) | `usuario.id`, a mesma identificação da autoria por referência | FR-004, FR-014 |
| `roles` | array de string, um item | `MEDICO`, `ENFERMEIRO` ou `PACIENTE`, sem `ROLE_` | FR-004, ADR-007 |
| `pacienteId` | string (UUID) | `usuario.paciente_id`; **presente só** quando `roles = ["PACIENTE"]` | FR-005, FR-012, CA5, CA6 |
| `iss` | string | `agendamento-service` | ADR-007 |
| `iat` | número (segundos) | instante da emissão | — |
| `exp` | número (segundos) | `iat + 3600` | FR-004, CA1 |

Exemplo de payload (paciente):

```json
{
  "sub": "paciente.maria",
  "uid": "d1000000-0000-4000-8000-000000000003",
  "roles": ["PACIENTE"],
  "pacienteId": "a1000000-0000-4000-8000-000000000001",
  "iss": "agendamento-service",
  "iat": 1797688800,
  "exp": 1797692400
}
```

## Verificação (os dois serviços)

Um token só é aceito se: a assinatura confere com a chave pública; `exp` está no futuro
(tolerância de relógio padrão do Spring, 60 s); `iss` é `agendamento-service`. As authorities
são `ROLE_` + cada item de `roles`. Qualquer falha é **401** (FR-007, CA7–CA9).

## Respostas de segurança (HTTP, antes da regra de negócio)

Corpo `application/problem+json` (RFC 9457) em todas.

| Situação | Status | `WWW-Authenticate` | `type` |
| --- | --- | --- | --- |
| Token ausente, expirado, adulterado, de outra chave ou de outro emissor | 401 | `Bearer` | `/problemas/nao-autenticado` |
| Perfil sem permissão para a operação | 403 | — | `/problemas/acesso-negado` |
| Credenciais erradas no `POST /api/v1/auth/token` | 401 | `Basic realm="agendamento"` | `/problemas/credenciais-invalidas` |

O prefixo de `type` é `https://hospital.example`, como nos demais erros do roadmap. O `detail`
nunca diz por que o token foi recusado (ausente, expirado ou adulterado), para não orientar quem
tenta forjá-lo; o motivo vai para o log.
