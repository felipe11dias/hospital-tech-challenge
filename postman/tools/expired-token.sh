#!/usr/bin/env sh
# Imprime um JWT do dr.house assinado com a chave privada local, mas vencido há uma hora.
# A collection usa este token no cenário "token expirado" (F1 CA8): só a chave do próprio
# ambiente produz um token que passa pela assinatura e é recusado pela validade.
#
# Uso: sh postman/tools/expired-token.sh [caminho da chave privada]
# Padrão: certs/private.pem (o mesmo par do docker compose). Exige o OpenSSL.
set -eu

key="${1:-${JWT_PRIVATE_KEY_FILE:-certs/private.pem}}"
if [ ! -f "$key" ]; then
  echo "Chave privada não encontrada: $key (gere o par como no README, seção 3)" >&2
  exit 1
fi

b64url() { openssl base64 -A | tr '+/' '-_' | tr -d '='; }

now=$(date +%s)
issued_at=$((now - 7200))
expires_at=$((now - 3600))

header=$(printf '%s' '{"alg":"RS256","typ":"JWT"}' | b64url)
payload=$(printf '{"iss":"scheduling-service","sub":"dr.house","uid":"d1000000-0000-4000-8000-000000000001","roles":["DOCTOR"],"iat":%s,"exp":%s}' "$issued_at" "$expires_at" | b64url)
signature=$(printf '%s.%s' "$header" "$payload" | openssl dgst -sha256 -sign "$key" -binary | b64url)

printf '%s.%s.%s\n' "$header" "$payload" "$signature"
