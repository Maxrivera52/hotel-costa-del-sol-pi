#!/usr/bin/env bash
# ==============================================================================
# Instala en el ejecutor de GitHub Actions (Ubuntu) el cliente de PostgreSQL de
# la misma version mayor que el servidor: pg_dump no puede respaldar un servidor
# mas nuevo que el, y la restauracion debe hacerse con la misma version.
#
# Uso:  instalar_cliente_postgres.sh [version_mayor]
#   Sin argumento, consulta la version al servidor indicado en DATABASE_URL.
# Deja la version en la salida "major" del paso y agrega los binarios al PATH.
# ==============================================================================
set -euo pipefail

MAJOR="${1:-}"

if ! command -v psql >/dev/null 2>&1; then
    sudo apt-get update -qq
    sudo apt-get install -y -qq postgresql-client
fi

if [ -z "$MAJOR" ]; then
    [ -n "${DATABASE_URL:-}" ] || { echo "Falta DATABASE_URL o la version como argumento" >&2; exit 1; }
    # La base esta en modo serverless: la primera conexion la reactiva y puede tardar.
    NUMERO=""
    for intento in 1 2 3 4 5; do
        NUMERO="$(PGCONNECT_TIMEOUT=30 psql "$DATABASE_URL" -X -At -c 'SHOW server_version_num' 2>/dev/null)" && [ -n "$NUMERO" ] && break
        echo "La base de datos aun no responde (intento $intento de 5)"
        sleep 10
    done
    [ -n "$NUMERO" ] || { echo "No se pudo conectar a PostgreSQL" >&2; exit 1; }
    MAJOR=$((NUMERO / 10000))
fi
echo "Version mayor de PostgreSQL: $MAJOR"

if [ ! -x "/usr/lib/postgresql/$MAJOR/bin/pg_dump" ]; then
    # Repositorio oficial de PostgreSQL (apt.postgresql.org)
    sudo apt-get install -y -qq postgresql-common
    sudo /usr/share/postgresql-common/pgdg/apt.postgresql.org.sh -y
    sudo apt-get install -y -qq "postgresql-client-$MAJOR"
fi

"/usr/lib/postgresql/$MAJOR/bin/pg_dump" --version

if [ -n "${GITHUB_PATH:-}" ]; then echo "/usr/lib/postgresql/$MAJOR/bin" >> "$GITHUB_PATH"; fi
if [ -n "${GITHUB_OUTPUT:-}" ]; then echo "major=$MAJOR" >> "$GITHUB_OUTPUT"; fi
