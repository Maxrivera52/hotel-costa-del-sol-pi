#!/usr/bin/env bash
# ==============================================================================
# Alertas como incidencias de GitHub - Hotel Wyndham Costa del Sol Chiclayo
#
# Uso desde un workflow (requiere la CLI gh y GH_TOKEN con permiso issues: write):
#   alerta_github.sh abrir  "<titulo>" "<detalle>"   abre la incidencia o comenta la que ya esta abierta
#   alerta_github.sh cerrar "<titulo>" "<detalle>"   cierra la incidencia abierta, si existe
#
# Una sola incidencia abierta por titulo: las alertas repetidas se agregan como
# comentarios y la recuperacion la cierra, dejando el historial del incidente.
# ==============================================================================
set -euo pipefail

ACCION="${1:-}"; TITULO="${2:-}"; DETALLE="${3:-}"
[ -n "$ACCION" ] && [ -n "$TITULO" ] || { echo "Uso: $0 abrir|cerrar \"titulo\" \"detalle\"" >&2; exit 1; }

NUMERO="$(gh issue list --state open --limit 100 --json number,title \
    --jq "map(select(.title == \"$TITULO\")) | first | .number // empty")"

case "$ACCION" in
    abrir)
        if [ -n "$NUMERO" ]; then
            gh issue comment "$NUMERO" --body "$DETALLE"
            echo "Alerta agregada a la incidencia #$NUMERO"
        else
            gh issue create --title "$TITULO" --body "$DETALLE"
        fi
        ;;
    cerrar)
        if [ -n "$NUMERO" ]; then
            gh issue close "$NUMERO" --comment "$DETALLE"
            echo "Incidencia #$NUMERO cerrada"
        else
            echo "Sin incidencia abierta: nada que cerrar"
        fi
        ;;
    *)
        echo "Accion desconocida: $ACCION" >&2; exit 1 ;;
esac
