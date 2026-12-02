#!/usr/bin/env bash
# ==============================================================================
# Respaldo de PostgreSQL - Hotel Wyndham Costa del Sol Chiclayo
#
# Genera una copia con pg_dump, comprueba que sea legible con pg_restore,
# calcula su SHA-256, la cifra (si hay frase de paso) y elimina copias antiguas.
#
# Variables de entorno:
#   DATABASE_URL       (obligatoria) postgresql://usuario:clave@host:puerto/base
#   BACKUP_DIR         carpeta de destino                     (por defecto ./respaldos)
#   BACKUP_PASSPHRASE  frase para cifrar con AES-256; sin ella la copia queda sin cifrar
#   EXIGIR_CIFRADO     1 = falla si no hay frase de paso      (por defecto 0)
#   RETENCION_DIAS     dias que se conservan las copias       (por defecto 14)
#
# Codigos de salida: 0 correcto, 1 fallo (se conserva la ultima copia valida).
# ==============================================================================
set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-./respaldos}"
RETENCION_DIAS="${RETENCION_DIAS:-14}"
EXIGIR_CIFRADO="${EXIGIR_CIFRADO:-0}"
PREFIJO="hotel_costa_sol"
MARCA="$(date -u +%Y%m%d_%H%M%S)"
REGISTRO="$BACKUP_DIR/registro_respaldos.csv"
BLOQUEO="$BACKUP_DIR/.respaldo.lock"
TEMPORAL=""

registrar() { echo "[$(date -u +%Y-%m-%dT%H:%M:%SZ)] $*"; }

fallar() {
    registrar "ALERTA: $*" >&2
    if [ -d "$BACKUP_DIR" ]; then
        [ -f "$REGISTRO" ] || echo "fecha_utc,archivo,bytes,sha256,objetos,cifrado,resultado" > "$REGISTRO"
        echo "$(date -u +%Y-%m-%dT%H:%M:%SZ),,,,,,FALLO: $*" >> "$REGISTRO"
    fi
    exit 1
}

limpiar() {
    if [ -n "$TEMPORAL" ]; then rm -f "$TEMPORAL"; fi
    rmdir "$BLOQUEO" 2>/dev/null || true
}

[ -n "${DATABASE_URL:-}" ] || { registrar "ALERTA: falta la variable DATABASE_URL" >&2; exit 1; }
for herramienta in pg_dump pg_restore sha256sum; do
    command -v "$herramienta" >/dev/null 2>&1 || { registrar "ALERTA: no se encontro $herramienta en el PATH" >&2; exit 1; }
done
if [ -z "${BACKUP_PASSPHRASE:-}" ] && [ "$EXIGIR_CIFRADO" = "1" ]; then
    registrar "ALERTA: EXIGIR_CIFRADO=1 pero falta BACKUP_PASSPHRASE" >&2; exit 1
fi

mkdir -p "$BACKUP_DIR"

# Evita dos ejecuciones simultaneas: mkdir es atomico.
if ! mkdir "$BLOQUEO" 2>/dev/null; then
    registrar "ALERTA: ya hay un respaldo en curso ($BLOQUEO). No se inicia otro." >&2
    exit 1
fi
trap limpiar EXIT

TEMPORAL="$BACKUP_DIR/.${PREFIJO}_${MARCA}.tmp"
FINAL="$BACKUP_DIR/${PREFIJO}_${MARCA}.dump"

registrar "Iniciando pg_dump ($(pg_dump --version))"
# Formato personalizado (-Fc): comprimido y restaurable con pg_restore.
pg_dump --dbname="$DATABASE_URL" --format=custom --no-owner --no-privileges --file="$TEMPORAL" \
    || fallar "pg_dump termino con error"

[ -s "$TEMPORAL" ] || fallar "pg_dump genero un archivo vacio"

# La copia solo se acepta si pg_restore puede leer su indice.
OBJETOS="$(pg_restore --list "$TEMPORAL" | grep -c -v '^;' || true)"
[ "${OBJETOS:-0}" -gt 0 ] || fallar "pg_restore no pudo listar el contenido de la copia"
TABLAS="$(pg_restore --list "$TEMPORAL" | grep -c ' TABLE DATA ' || true)"

mv "$TEMPORAL" "$FINAL"
TEMPORAL=""
CIFRADO="no"

if [ -n "${BACKUP_PASSPHRASE:-}" ]; then
    command -v openssl >/dev/null 2>&1 || fallar "se pidio cifrar pero no se encontro openssl"
    openssl enc -aes-256-cbc -pbkdf2 -iter 200000 -salt -in "$FINAL" -out "$FINAL.enc" -pass env:BACKUP_PASSPHRASE \
        || { rm -f "$FINAL.enc"; fallar "no se pudo cifrar la copia"; }
    rm -f "$FINAL"
    FINAL="$FINAL.enc"
    CIFRADO="si"
fi

SHA="$(sha256sum "$FINAL" | cut -d' ' -f1)"
BYTES="$(wc -c < "$FINAL" | tr -d ' ')"
echo "$SHA  $(basename "$FINAL")" > "$FINAL.sha256"

[ -f "$REGISTRO" ] || echo "fecha_utc,archivo,bytes,sha256,objetos,cifrado,resultado" > "$REGISTRO"
echo "$(date -u +%Y-%m-%dT%H:%M:%SZ),$(basename "$FINAL"),$BYTES,$SHA,$OBJETOS,$CIFRADO,OK" >> "$REGISTRO"

# Rotacion: solo se borran copias antiguas despues de tener una nueva valida.
ELIMINADAS="$(find "$BACKUP_DIR" -maxdepth 1 -type f -name "${PREFIJO}_*.dump*" -mtime +"$RETENCION_DIAS" -print -delete | wc -l | tr -d ' ')"

registrar "Respaldo correcto: $(basename "$FINAL")"
registrar "  bytes=$BYTES  objetos=$OBJETOS  tablas_con_datos=$TABLAS  cifrado=$CIFRADO"
registrar "  sha256=$SHA"
registrar "  copias antiguas eliminadas (mas de $RETENCION_DIAS dias): $ELIMINADAS"

if [ -n "${GITHUB_OUTPUT:-}" ]; then
    echo "archivo=$FINAL" >> "$GITHUB_OUTPUT"
fi
if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    {
        echo "### Respaldo de PostgreSQL"
        echo ""
        echo "| Dato | Valor |"
        echo "|---|---|"
        echo "| Archivo | \`$(basename "$FINAL")\` |"
        echo "| Tamaño | $BYTES bytes |"
        echo "| Objetos en la copia | $OBJETOS ($TABLAS tablas con datos) |"
        echo "| Cifrado AES-256 | $CIFRADO |"
        echo "| SHA-256 | \`$SHA\` |"
    } >> "$GITHUB_STEP_SUMMARY"
fi
