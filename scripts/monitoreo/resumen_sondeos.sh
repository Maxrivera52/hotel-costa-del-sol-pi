#!/usr/bin/env bash
# ==============================================================================
# Resumen de sondeos - Hotel Wyndham Costa del Sol Chiclayo
#
# Lee uno o varios CSV generados por sondeo_disponibilidad.sh y calcula, por
# control: mediciones, disponibilidad, latencia p50, p95 y maxima, y cuantas
# superaron el umbral. La latencia solo considera las respuestas correctas.
# El control "arranque" es la primera solicitud, que reactiva los servicios
# serverless: se informa aparte y no cuenta en la columna de lentas.
#
# Uso:  resumen_sondeos.sh [--markdown] archivo.csv [otro.csv ...]
#   UMBRAL_MS  umbral de latencia (por defecto 1000)
# ==============================================================================
set -euo pipefail

FORMATO="texto"
if [ "${1:-}" = "--markdown" ]; then FORMATO="markdown"; shift; fi
[ "$#" -ge 1 ] || { echo "Uso: $0 [--markdown] archivo.csv [...]" >&2; exit 1; }
UMBRAL_MS="${UMBRAL_MS:-1000}"

# Se descartan las cabeceras y se ordena por control y latencia: asi el percentil
# se obtiene por posicion sin depender de extensiones de awk.
cat "$@" | grep -v '^fecha_utc,' | sort -t, -k2,2 -k4,4n | awk -F, -v formato="$FORMATO" -v umbral="$UMBRAL_MS" '
function cerrar(   p50, p95, maximo, disp) {
    if (control == "") return
    if (n_ok > 0) {
        p50 = valores[int((n_ok * 50 + 99) / 100)]
        p95 = valores[int((n_ok * 95 + 99) / 100)]
        maximo = valores[n_ok]
    } else { p50 = "-"; p95 = "-"; maximo = "-" }
    disp = sprintf("%.2f", 100 * n_ok / n)
    if (formato == "markdown")
        printf "| %s | %d | %s %% | %s | %s | %s | %d |\n", control, n, disp, p50, p95, maximo, lentos
    else
        printf "%-22s %6d %9s %% %8s %8s %8s %7d\n", control, n, disp, p50, p95, maximo, lentos
    total += n; total_ok += n_ok
}
BEGIN {
    if (formato == "markdown") {
        print "| Control | Mediciones | Disponibilidad | p50 (ms) | p95 (ms) | Máx (ms) | Sobre " umbral " ms |"
        print "|---|---|---|---|---|---|---|"
    } else {
        printf "%-22s %6s %11s %8s %8s %8s %7s\n", "control", "n", "disponib.", "p50", "p95", "max", "lentas"
    }
}
{
    if ($2 != control) { cerrar(); control = $2; n = 0; n_ok = 0; lentos = 0; delete valores }
    n++
    if ($5 != "FALLO") { n_ok++; valores[n_ok] = $4 + 0; if ($5 == "LENTO") lentos++ }
    if (desde == "" || $1 < desde) desde = $1
    if ($1 > hasta) hasta = $1
}
END {
    cerrar()
    if (total > 0) {
        if (formato == "markdown") print ""
        printf "Periodo: %s a %s (UTC). Mediciones: %d. Disponibilidad global: %.2f %%.\n", desde, hasta, total, 100 * total_ok / total
    } else {
        print "Sin mediciones."
    }
}'
