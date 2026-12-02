#!/usr/bin/env bash
# ==============================================================================
# Ensayo de restauracion de PostgreSQL - Hotel Wyndham Costa del Sol Chiclayo
#
# Restaura una copia en una base NUEVA y aislada, ejecuta los controles de
# verificar_consistencia.sql, mide el tiempo y elimina la base de prueba.
# Nunca escribe sobre una base existente: crea la suya y solo borra esa.
#
# Uso:  restaurar_y_verificar.sh <archivo.dump | archivo.dump.enc>
#
# Variables de entorno:
#   RESTORE_ADMIN_URL  (obligatoria) conexion al servidor de pruebas, a una base de
#                      mantenimiento: postgresql://postgres:clave@localhost:5432/postgres
#   BACKUP_PASSPHRASE  frase de paso, si la copia esta cifrada (.enc)
#   CONSERVAR_BD       1 = no eliminar la base restaurada al terminar (por defecto 0)
#
# Codigos de salida: 0 restauracion y controles correctos, 1 fallo.
# ==============================================================================
set -euo pipefail

registrar() { echo "[$(date -u +%Y-%m-%dT%H:%M:%SZ)] $*"; }
fallar() { registrar "ALERTA: $*" >&2; exit 1; }

ARCHIVO="${1:-}"
[ -n "$ARCHIVO" ] && [ -f "$ARCHIVO" ] || fallar "indique el archivo de respaldo a restaurar"
[ -n "${RESTORE_ADMIN_URL:-}" ] || fallar "falta la variable RESTORE_ADMIN_URL"
for herramienta in pg_restore psql sha256sum; do
    command -v "$herramienta" >/dev/null 2>&1 || fallar "no se encontro $herramienta en el PATH"
done

DIRECTORIO_SCRIPT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SQL_CONTROLES="$DIRECTORIO_SCRIPT/verificar_consistencia.sql"
[ -f "$SQL_CONTROLES" ] || fallar "no se encontro verificar_consistencia.sql"

BASE_PRUEBA="restauracion_prueba_$(date -u +%Y%m%d_%H%M%S)"
DESCIFRADO=""
BASE_CREADA=0

# Construye la URL de la base de prueba a partir de la de mantenimiento,
# conservando los parametros (?sslmode=...).
SIN_PARAMETROS="${RESTORE_ADMIN_URL%%\?*}"
PARAMETROS=""
if [ "$SIN_PARAMETROS" != "$RESTORE_ADMIN_URL" ]; then PARAMETROS="?${RESTORE_ADMIN_URL#*\?}"; fi
URL_PRUEBA="${SIN_PARAMETROS%/*}/${BASE_PRUEBA}${PARAMETROS}"

limpiar() {
    if [ -n "$DESCIFRADO" ]; then rm -f "$DESCIFRADO"; fi
    if [ "$BASE_CREADA" = "1" ] && [ "${CONSERVAR_BD:-0}" != "1" ]; then
        psql "$RESTORE_ADMIN_URL" -q -v ON_ERROR_STOP=1 -c "DROP DATABASE IF EXISTS \"$BASE_PRUEBA\"" >/dev/null 2>&1 \
            && registrar "Base de prueba eliminada: $BASE_PRUEBA" \
            || registrar "AVISO: no se pudo eliminar la base de prueba $BASE_PRUEBA" >&2
    fi
}
trap limpiar EXIT

INICIO="$(date +%s)"

# 1. Integridad del archivo, si existe su huella SHA-256
if [ -f "$ARCHIVO.sha256" ]; then
    ESPERADO="$(cut -d' ' -f1 < "$ARCHIVO.sha256")"
    OBTENIDO="$(sha256sum "$ARCHIVO" | cut -d' ' -f1)"
    [ "$ESPERADO" = "$OBTENIDO" ] || fallar "la huella SHA-256 no coincide: la copia esta alterada o incompleta"
    registrar "Huella SHA-256 verificada"
else
    registrar "AVISO: no hay archivo .sha256 junto a la copia; se omite la comprobacion de huella"
fi

# 2. Descifrado
ORIGEN="$ARCHIVO"
case "$ARCHIVO" in
    *.enc)
        [ -n "${BACKUP_PASSPHRASE:-}" ] || fallar "la copia esta cifrada y falta BACKUP_PASSPHRASE"
        command -v openssl >/dev/null 2>&1 || fallar "no se encontro openssl para descifrar"
        DESCIFRADO="$(dirname "$ARCHIVO")/.restauracion_$$.dump"
        openssl enc -d -aes-256-cbc -pbkdf2 -iter 200000 -in "$ARCHIVO" -out "$DESCIFRADO" -pass env:BACKUP_PASSPHRASE \
            || fallar "no se pudo descifrar la copia (frase de paso incorrecta o archivo dañado)"
        ORIGEN="$DESCIFRADO"
        registrar "Copia descifrada"
        ;;
esac

# 3. Base aislada
EXISTE="$(psql "$RESTORE_ADMIN_URL" -At -v ON_ERROR_STOP=1 -c "SELECT COUNT(*) FROM pg_database WHERE datname = '$BASE_PRUEBA'")" \
    || fallar "no se pudo conectar al servidor de pruebas"
[ "$EXISTE" = "0" ] || fallar "la base $BASE_PRUEBA ya existe; no se sobrescribe"
psql "$RESTORE_ADMIN_URL" -q -v ON_ERROR_STOP=1 -c "CREATE DATABASE \"$BASE_PRUEBA\"" || fallar "no se pudo crear la base de prueba"
BASE_CREADA=1
registrar "Base de prueba creada: $BASE_PRUEBA"

# 4. Restauracion
registrar "Restaurando con $(pg_restore --version)"
pg_restore --dbname="$URL_PRUEBA" --no-owner --no-privileges --exit-on-error "$ORIGEN" \
    || fallar "pg_restore termino con error"
FIN_RESTAURACION="$(date +%s)"

# 5. Controles de consistencia
registrar "Ejecutando controles de consistencia"
SALIDA_CONTROLES="$(psql "$URL_PRUEBA" -X -q -v ON_ERROR_STOP=1 -f "$SQL_CONTROLES" 2>&1)" || {
    echo "$SALIDA_CONTROLES"
    fallar "la copia restaurada no supero los controles de consistencia"
}
echo "$SALIDA_CONTROLES"

FIN="$(date +%s)"
registrar "Ensayo de restauracion correcto"
registrar "  restauracion: $((FIN_RESTAURACION - INICIO)) s   total con controles: $((FIN - INICIO)) s"

if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    {
        echo "### Ensayo de restauración"
        echo ""
        echo "- Copia: \`$(basename "$ARCHIVO")\`"
        echo "- Restauración: $((FIN_RESTAURACION - INICIO)) s · total con controles: $((FIN - INICIO)) s"
        echo ""
        echo '```'
        echo "$SALIDA_CONTROLES"
        echo '```'
    } >> "$GITHUB_STEP_SUMMARY"
fi
