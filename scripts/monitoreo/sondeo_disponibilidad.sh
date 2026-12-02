#!/usr/bin/env bash
# ==============================================================================
# Sondeo de disponibilidad y latencia - Hotel Wyndham Costa del Sol Chiclayo
#
# Consulta las rutas publicas del portal, registra codigo HTTP y latencia en un
# CSV y, si se indica DATABASE_URL, comprueba PostgreSQL con una consulta de
# solo lectura. Una ruta se declara CRITICA cuando falla en todos los intentos
# consecutivos (por defecto, tres).
#
# Los servicios de Railway estan en modo serverless: se duermen tras unos minutos
# sin trafico y la primera solicitud los reactiva. Por eso el sondeo empieza con
# una solicitud de arranque, con mas tiempo de espera, que se registra aparte y
# no cuenta como lentitud.
#
# Variables de entorno:
#   BASE_URL            sitio a vigilar (por defecto, el portal publicado en Railway)
#   RUTAS               rutas separadas por espacios
#   RONDAS              numero de rondas de medicion          (por defecto 1)
#   INTERVALO_S         segundos entre rondas                 (por defecto 10)
#   UMBRAL_MS           latencia a partir de la cual es LENTO (por defecto 1000)
#   INTENTOS            intentos consecutivos antes de CRITICO (por defecto 3)
#   ESPERA_REINTENTO_S  segundos entre intentos               (por defecto 20)
#   TIEMPO_MAX_S        tiempo maximo por solicitud           (por defecto 15)
#   DESPERTAR           1 = solicitud de arranque previa      (por defecto 1)
#   TIEMPO_ARRANQUE_S   tiempo maximo de la solicitud de arranque (por defecto 90)
#   REGISTRO_CSV        archivo donde se agregan las mediciones
#   DATABASE_URL        opcional: postgresql://... para comprobar la base de datos
#
# Codigos de salida: 0 disponible, 2 al menos un control critico.
# ==============================================================================
set -uo pipefail

BASE_URL="${BASE_URL:-https://hotel-costa-del-sol-pi-production.up.railway.app}"
RUTAS="${RUTAS:-/index.xhtml /login.xhtml /paquetes.xhtml /restaurante.xhtml}"
RONDAS="${RONDAS:-1}"
INTERVALO_S="${INTERVALO_S:-10}"
UMBRAL_MS="${UMBRAL_MS:-1000}"
INTENTOS="${INTENTOS:-3}"
ESPERA_REINTENTO_S="${ESPERA_REINTENTO_S:-20}"
TIEMPO_MAX_S="${TIEMPO_MAX_S:-15}"
DESPERTAR="${DESPERTAR:-1}"
TIEMPO_ARRANQUE_S="${TIEMPO_ARRANQUE_S:-90}"
REGISTRO_CSV="${REGISTRO_CSV:-./registros_monitoreo/sondeos_$(date -u +%Y%m%d).csv}"

mkdir -p "$(dirname "$REGISTRO_CSV")"
[ -f "$REGISTRO_CSV" ] || echo "fecha_utc,control,http,ms,estado" > "$REGISTRO_CSV"

TOTAL=0; LENTOS=0; FALLOS=0
CRITICOS=""

ahora() { date -u +%Y-%m-%dT%H:%M:%SZ; }

anotar() {   # control http ms estado
    echo "$(ahora),$1,$2,$3,$4" >> "$REGISTRO_CSV"
    printf '%s  %-22s http=%-3s %6s ms  %s\n' "$(ahora)" "$1" "$2" "$3" "$4"
    TOTAL=$((TOTAL + 1))
}

medir_ruta() {   # ruta [tiempo_max] -> deja MEDIDA_HTTP y MEDIDA_MS; devuelve 0 si respondio 200
    local respuesta http segundos
    respuesta="$(curl -s -o /dev/null -w '%{http_code} %{time_total}' --max-time "${2:-$TIEMPO_MAX_S}" "$BASE_URL$1" 2>/dev/null)" || true
    http="${respuesta%% *}"; segundos="${respuesta##* }"
    [ -n "$http" ] || http="000"
    MEDIDA_HTTP="$http"
    MEDIDA_MS="$(awk -v s="${segundos:-0}" 'BEGIN { printf "%d", s * 1000 }')"
    [ "$http" = "200" ]
}

despertar() {   # reactiva los servicios dormidos y registra cuanto tardo el arranque
    local ruta="${RUTAS%% *}" intento=1
    while :; do
        if medir_ruta "$ruta" "$TIEMPO_ARRANQUE_S"; then
            anotar "arranque" "$MEDIDA_HTTP" "$MEDIDA_MS" "ARRANQUE"
            return 0
        fi
        anotar "arranque" "$MEDIDA_HTTP" "$MEDIDA_MS" "FALLO"; FALLOS=$((FALLOS + 1))
        if [ "$intento" -ge "$INTENTOS" ]; then
            CRITICOS="$CRITICOS arranque"
            return 1
        fi
        intento=$((intento + 1))
        sleep "$ESPERA_REINTENTO_S"
    done
}

sondear_ruta() {
    local ruta="$1" intento=1
    while :; do
        if medir_ruta "$ruta"; then
            if [ "$MEDIDA_MS" -gt "$UMBRAL_MS" ]; then
                anotar "$ruta" "$MEDIDA_HTTP" "$MEDIDA_MS" "LENTO"; LENTOS=$((LENTOS + 1))
            else
                anotar "$ruta" "$MEDIDA_HTTP" "$MEDIDA_MS" "OK"
            fi
            return 0
        fi
        anotar "$ruta" "$MEDIDA_HTTP" "$MEDIDA_MS" "FALLO"; FALLOS=$((FALLOS + 1))
        if [ "$intento" -ge "$INTENTOS" ]; then
            CRITICOS="$CRITICOS $ruta"
            return 1
        fi
        intento=$((intento + 1))
        sleep "$ESPERA_REINTENTO_S"
    done
}

sondear_base_datos() {
    local inicio fin ms intento=1
    while :; do
        inicio="$(date +%s%N)"
        if PGCONNECT_TIMEOUT="$TIEMPO_MAX_S" psql "$DATABASE_URL" -X -At -c "SELECT 1" >/dev/null 2>&1; then
            fin="$(date +%s%N)"; ms=$(( (fin - inicio) / 1000000 ))
            anotar "postgresql" "-" "$ms" "OK"
            return 0
        fi
        fin="$(date +%s%N)"; ms=$(( (fin - inicio) / 1000000 ))
        anotar "postgresql" "-" "$ms" "FALLO"; FALLOS=$((FALLOS + 1))
        if [ "$intento" -ge "$INTENTOS" ]; then
            CRITICOS="$CRITICOS postgresql"
            return 1
        fi
        intento=$((intento + 1))
        sleep "$ESPERA_REINTENTO_S"
    done
}

echo "Sondeo de $BASE_URL  (rondas=$RONDAS, umbral=${UMBRAL_MS} ms, intentos=$INTENTOS)"
if [ "$DESPERTAR" = "1" ]; then despertar || true; fi
ronda=1
while [ "$ronda" -le "$RONDAS" ]; do
    for ruta in $RUTAS; do
        sondear_ruta "$ruta" || true
    done
    if [ -n "${DATABASE_URL:-}" ]; then
        if command -v psql >/dev/null 2>&1; then
            sondear_base_datos || true
        elif [ "$ronda" = "1" ]; then
            echo "AVISO: se indico DATABASE_URL pero no hay psql; se omite el control de PostgreSQL" >&2
        fi
    fi
    [ "$ronda" -lt "$RONDAS" ] && sleep "$INTERVALO_S"
    ronda=$((ronda + 1))
done

echo "Mediciones: $TOTAL   lentas: $LENTOS   fallidas: $FALLOS"

if [ -n "${GITHUB_OUTPUT:-}" ]; then
    echo "criticos=$(echo $CRITICOS | tr ' ' '\n' | sort -u | tr '\n' ' ')" >> "$GITHUB_OUTPUT"
    echo "registro=$REGISTRO_CSV" >> "$GITHUB_OUTPUT"
fi

if [ -n "$CRITICOS" ]; then
    echo "ALERTA CRITICA: sin respuesta correcta tras $INTENTOS intentos consecutivos en:$(echo $CRITICOS | tr ' ' '\n' | sort -u | tr '\n' ' ')" >&2
    exit 2
fi
echo "Portal disponible."
exit 0
