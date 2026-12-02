# Scripts de operación

Monitoreo y mantenimiento del sistema del Hotel Wyndham Costa del Sol Chiclayo.
Las tareas se programan con cron en GitHub Actions (`.github/workflows`); los mismos
scripts se pueden ejecutar a mano o desde el cron de un servidor (`mantenimiento/crontab.ejemplo`).

## Tareas programadas

| Tarea | Workflow | Cron (UTC) | Hora de Lima | Script |
|---|---|---|---|---|
| Respaldo de PostgreSQL | `respaldo-postgres.yml` | `0 7 * * *` | Diario, 02:00 | `mantenimiento/respaldo_postgres.sh` |
| Ensayo de restauración | `ensayo-restauracion.yml` | `0 8 * * 0` | Domingos, 03:00 | `mantenimiento/restaurar_y_verificar.sh` |
| Sondeo de disponibilidad | `monitoreo.yml` | `5 1,7,13,19 * * *` | 20:05, 02:05, 08:05 y 14:05 | `monitoreo/sondeo_disponibilidad.sh` |
| Reporte diario de latencia | `reporte-monitoreo.yml` | `5 13 * * *` | Diario, 08:05 | `monitoreo/sondeo_disponibilidad.sh` y `monitoreo/resumen_sondeos.sh` |

GitHub puede iniciar una tarea programada con algunos minutos de retraso, y desactiva las
tareas programadas de un repositorio público tras 60 días sin actividad en él.

### Por qué el sondeo no es cada 5 minutos

Los servicios de Railway están en modo serverless: se duermen tras unos minutos sin tráfico
y la primera solicitud los reactiva (unos segundos de espera). Cada sondeo los mantiene
encendidos unos minutos, así que un sondeo cada 5 minutos los dejaría activos todo el día y
aumentaría el consumo. Con cuatro sondeos diarios, el respaldo y el reporte, el tiempo
adicional encendido es de alrededor de una hora al día. Para cambiar la frecuencia basta
editar la línea `cron` de `monitoreo.yml`.

El sondeo empieza con una solicitud de arranque, con hasta 90 segundos de espera, que se
registra como control `arranque` y no cuenta como lentitud.

## Configuración en GitHub

En *Settings > Secrets and variables > Actions > New repository secret*:

| Secreto | Valor | Lo usan |
|---|---|---|
| `DATABASE_URL` | URL pública de PostgreSQL en Railway (`postgresql://usuario:clave@host:puerto/base`) | Respaldo; sondeo (opcional) |
| `BACKUP_PASSPHRASE` | Frase larga y secreta para cifrar las copias | Respaldo y ensayo de restauración |

El repositorio es público y cualquier usuario de GitHub puede descargar sus artefactos, por
eso el respaldo solo publica la copia cifrada con AES-256 y el workflow falla si falta la
frase de paso. Quien pierda la frase no podrá restaurar las copias: guárdela fuera de GitHub.

Sin `DATABASE_URL`, el sondeo vigila solo el portal y el respaldo falla con un mensaje claro.

## Mantenimiento

### `mantenimiento/respaldo_postgres.sh`

1. Impide dos ejecuciones simultáneas.
2. Genera la copia con `pg_dump` en un archivo temporal.
3. La acepta solo si `pg_restore --list` puede leer su índice.
4. La cifra con AES-256 (si hay `BACKUP_PASSPHRASE`) y calcula su SHA-256.
5. Anota el resultado en `registro_respaldos.csv`.
6. Borra las copias con más de `RETENCION_DIAS` días (14 por defecto), solo después de tener una nueva válida.

Si algo falla termina con código 1, escribe `ALERTA` y conserva la última copia válida.

```bash
export DATABASE_URL='postgresql://postgres:clave@localhost:5432/hotel_costa_sol_pi'
export BACKUP_PASSPHRASE='frase larga y secreta'
bash scripts/mantenimiento/respaldo_postgres.sh        # deja la copia en ./respaldos
```

### `mantenimiento/restaurar_y_verificar.sh`

Restaura una copia en una base **nueva** (`restauracion_prueba_<fecha>`), ejecuta los 18
controles de `verificar_consistencia.sql` (estructura, datos maestros, integridad de
reservas, pagos, estancias y comprobantes), informa el tiempo empleado y elimina la base de
prueba. Nunca escribe sobre una base existente.

```bash
export RESTORE_ADMIN_URL='postgresql://postgres:clave@localhost:5432/postgres'
export BACKUP_PASSPHRASE='frase larga y secreta'
bash scripts/mantenimiento/restaurar_y_verificar.sh respaldos/hotel_costa_sol_AAAAMMDD_HHMMSS.dump.enc
```

En GitHub Actions la restauración se hace en un contenedor de PostgreSQL de la misma versión
que el servidor, dentro del ejecutor: no toca la base de producción.

### Recuperación ante un incidente

1. Descargar el artefacto `respaldo-postgres-<id>` de la última ejecución correcta del respaldo.
2. Comprobar la huella: `sha256sum -c hotel_costa_sol_*.dump.enc.sha256`.
3. Descifrar: `openssl enc -d -aes-256-cbc -pbkdf2 -iter 200000 -in copia.dump.enc -out copia.dump -pass env:BACKUP_PASSPHRASE`.
4. Ensayar primero con `restaurar_y_verificar.sh`.
5. Restaurar en la base de destino: `pg_restore --dbname="$DATABASE_URL" --no-owner --no-privileges --clean --if-exists copia.dump`.
   Este paso reemplaza los datos actuales: las operaciones posteriores a la copia se pierden y hay que conciliarlas.

## Monitoreo

### `monitoreo/sondeo_disponibilidad.sh`

Consulta `/index.xhtml`, `/login.xhtml`, `/paquetes.xhtml` y `/restaurante.xhtml`, registra
código HTTP y latencia en un CSV y clasifica cada medición:

| Estado | Condición |
|---|---|
| `OK` | HTTP 200 dentro del umbral (1 000 ms por defecto) |
| `LENTO` | HTTP 200 por encima del umbral |
| `FALLO` | Otro código o sin respuesta |
| Crítico | Tres `FALLO` consecutivos en un mismo control: el script termina con código 2 |

Con `DATABASE_URL` comprueba además PostgreSQL con `SELECT 1`.

```bash
bash scripts/monitoreo/sondeo_disponibilidad.sh                             # un sondeo
RONDAS=30 INTERVALO_S=10 bash scripts/monitoreo/sondeo_disponibilidad.sh    # muestra de 5 minutos
bash scripts/monitoreo/resumen_sondeos.sh registros_monitoreo/sondeos_*.csv # disponibilidad y p50/p95
```

### Alertas

Cuando un control queda en estado crítico, `monitoreo.yml` abre la incidencia
«ALERTA: portal no disponible» en el repositorio (o comenta la que ya esté abierta) y la
ejecución queda en rojo, con lo que GitHub avisa por correo. Cuando el servicio vuelve a
responder, el siguiente sondeo cierra la incidencia. El respaldo y el ensayo de restauración
usan el mismo mecanismo (`monitoreo/alerta_github.sh`).

## Otros scripts

- `rerun_db.ps1`: recrea la base local a partir de `schema_postgresql.sql`.
- `generate_capturas.py`: genera capturas de pantalla en `docs/capturas`.
