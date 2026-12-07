# Base de datos de PhishShield TQA (`phishshield_tqa`)

El TQA tiene su propia base, separada de las de PhishShield, en el mismo contenedor
`phishshield-db` (PostgreSQL 18). Guarda solo datos del centro de pruebas: el catálogo
de casos, las ejecuciones con sus resultados, pasos y métricas, y el lote de robustez.

| Tabla | Qué guarda |
|---|---|
| `qa_casos` | Los 28 casos (objetivo, datos, resultado esperado). |
| `qa_ejecuciones` | Cada ejecución: suite, estado, resultado global, reportes, correo. |
| `qa_resultados` | El resultado de cada caso dentro de una ejecución. |
| `qa_pasos` | Los pasos de cada caso (evidencia de API enmascarada, capturas). |
| `qa_metricas` | Métricas no funcionales (latencias, errores, matriz de confusión). |
| `qa_lote_robustez` | 90 URL etiquetadas para medir el detector (80 originales + 10 casos difíciles del 2026-12-07). |

## Scripts (`initdb/`)

- `01_esquema.sql`: las 6 tablas tal como estaban en la base real después de V12–V17,
  sacadas con `pg_dump --schema-only`. Respecto del volcado solo cambia esto (ver su
  encabezado): se agrega `fn_set_actualizado_en()` y se quita la FK
  `qa_ejecuciones.id_usuario → usuarios`, porque `usuarios` es de PhishShield. La columna
  queda con los ids históricos; las ejecuciones nuevas la dejan en `NULL`.
- `02_semilla.sql`: el catálogo y el lote para una instalación nueva. Está en ASCII
  (`U&'...'`) y es idempotente.

## Crear la base desde cero (desde la raíz del repo, en PowerShell)

```powershell
docker exec phishshield-db psql -U phishshield -d postgres -c "CREATE DATABASE phishshield_tqa;"
docker cp qa-backend\database\initdb\01_esquema.sql phishshield-db:/tmp/
docker cp qa-backend\database\initdb\02_semilla.sql phishshield-db:/tmp/
docker exec phishshield-db psql -U phishshield -d phishshield_tqa -v ON_ERROR_STOP=1 -f /tmp/01_esquema.sql
docker exec phishshield-db psql -U phishshield -d phishshield_tqa -v ON_ERROR_STOP=1 -f /tmp/02_semilla.sql
```

Se usa `docker cp` + `psql -f` en lugar de la tubería de PowerShell, que agrega un BOM.

## Cómo se creó la base actual (2026-12-06)

1. Respaldos previos de `phishshield` y `phishshield_qa` en `C:\respaldos-phishshield\`
   (`*-antes-qa-separado-20261206-2258.dump`).
2. `01_esquema.sql` sobre una base vacía.
3. Datos de las 6 tablas copiados desde `phishshield_qa` con
   `pg_dump --data-only -t 'qa_*'` + `pg_restore --single-transaction`. Ahí estaba el
   historial: 61 ejecuciones, porque las pruebas en vivo se hacían con el backend conectado
   a esa base.
4. Se sumaron las 2 ejecuciones (9 resultados) que solo estaban en `phishshield`, con ids
   nuevos y enlazadas por `uuid_publico` y por código de caso.

Conteos verificados después de la copia:

| Tabla | phishshield_qa | phishshield | phishshield_tqa |
|---|---:|---:|---:|
| qa_casos | 28 | 28 | 28 |
| qa_lote_robustez | 80 | 80 | 80 |
| qa_ejecuciones | 61 | 2 | 63 |
| qa_resultados | 209 | 9 | 218 |
| qa_pasos | 804 | 0 | 804 |
| qa_metricas | 292 | 0 | 292 |

El catálogo y el lote eran idénticos en las tres bases (mismo md5 del contenido). El
2026-12-07 se aplicó `database/migraciones/V18__quitar_modulo_qa.sql` en `phishshield` y en
`phishshield_qa` (respaldos previos `*-antes-v18-20261207-0035.dump`): las tablas `qa_*` ya
solo existen en `phishshield_tqa`.

## Cambios posteriores

| Fecha | Cambio | Respaldo previo |
|---|---|---|
| 2026-12-07 | 10 URL nuevas en `qa_lote_robustez` (hosting gratuito con marca, arroba antes del host, acortador, IP en decimal, homoglifos, sin esquema): de 80 a 90. Mismo SQL que el final de `02_semilla.sql` | `phishshield_tqa-antes-lote10-20261207-0108.dump` |
