#!/usr/bin/env bash
set -Eeuo pipefail

apply_migrations() {
  local database="$1"
  local directory="$2"
  local migration
  local -a migrations

  shopt -s nullglob
  migrations=("${directory}"/*.sql)
  if ((${#migrations[@]} == 0)); then
    echo "Nenhuma migration encontrada para ${database} em ${directory}" >&2
    exit 1
  fi

  for migration in "${migrations[@]}"; do
    echo "Aplicando $(basename "${migration}") em ${database}"
    psql --set ON_ERROR_STOP=1 \
      --username "${POSTGRES_USER}" \
      --dbname "${database}" \
      --file "${migration}"
  done
}

apply_migrations ferragista_auth /migrations/auth
apply_migrations ferragista_estoque /migrations/product-stock
apply_migrations ferragista_vendas /migrations/sales
apply_migrations ferragista_financeiro /migrations/financial
