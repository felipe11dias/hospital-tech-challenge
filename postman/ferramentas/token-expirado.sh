#!/usr/bin/env sh
# Imprime um JWT do dr.house assinado com a chave privada local, mas vencido há uma hora.
# A collection usa este token no cenário "token expirado" (F1 CA8): só a chave do próprio
# ambiente produz um token que passa pela assinatura e é recusado pela validade.
#
# Uso: sh postman/ferramentas/token-expirado.sh [caminho da chave privada]
# Padrão: certs/private.pem (o mesmo par do docker compose). Exige o OpenSSL.
set -eu

chave="${1:-${JWT_PRIVATE_KEY_FILE:-certs/private.pem}}"
if [ ! -f "$chave" ]; then
  echo "Chave privada não encontrada: $chave (gere o par como no README, seção 3)" >&2
  exit 1
fi

b64url() { openssl base64 -A | tr '+/' '-_' | tr -d '='; }

agora=$(date +%s)
emitido=$((agora - 7200))
expira=$((agora - 3600))

cabecalho=$(printf '%s' '{"alg":"RS256","typ":"JWT"}' | b64url)
corpo=$(printf '{"iss":"agendamento-service","sub":"dr.house","uid":"d1000000-0000-4000-8000-000000000001","roles":["MEDICO"],"iat":%s,"exp":%s}' "$emitido" "$expira" | b64url)
assinatura=$(printf '%s.%s' "$cabecalho" "$corpo" | openssl dgst -sha256 -sign "$chave" -binary | b64url)

printf '%s.%s.%s\n' "$cabecalho" "$corpo" "$assinatura"
