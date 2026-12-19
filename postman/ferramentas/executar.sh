#!/usr/bin/env sh
# Roda a collection inteira contra o docker compose local, como o avaliador faria no Postman:
#   1. gera o token expirado com a chave do ambiente (cenários 49 e 53);
#   2. cria o usuário com cadastro incoerente (cenário 55) e o remove no fim, mesmo se falhar;
#   3. roda o Newman (CLI oficial do Postman) e grava o relatório em postman/resultados/.
# O relatório alimenta os prints: python postman/ferramentas/gerar-prints.py
#
# Pré-requisitos: docker compose up --build -d com os três serviços de pé; Node.js (npx); OpenSSL.
set -eu

cd "$(dirname "$0")/../.."
mkdir -p postman/resultados

sh postman/ferramentas/dado-inconsistente.sh criar
trap 'sh postman/ferramentas/dado-inconsistente.sh remover' EXIT

expirado=$(sh postman/ferramentas/token-expirado.sh)

npx --yes newman@6.2.3 run postman/hospital.postman_collection.json \
  --environment postman/local.postman_environment.json \
  --env-var "tokenExpirado=$expirado" \
  --reporters cli,json \
  --reporter-json-export postman/resultados/newman.json \
  --color off
