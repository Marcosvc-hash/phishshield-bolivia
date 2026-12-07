# Registro de defectos — PhishShield Bolivia

> **Nota (2026-12-06):** este documento se escribió cuando el Centro de Pruebas era un módulo
> dentro de PhishShield. Desde el 2026-12-06 es un sistema aparte, **PhishShield TQA**
> (`qa-backend/` + `qa-frontend/`, base `phishshield_tqa`). Las rutas antiguas se conservan como
> registro histórico. Equivalencias: `backend/.../qa` → `qa-backend/.../pruebas`; `/api/admin/qa` →
> `/api/qa` en el puerto 8090; pantalla `/admin/qa` → `http://localhost:4300`; `QA_PERMITIR_BASE_REAL` →
> `QA_URLS_PERMITIDAS`; variables en `qa-backend/.env`. Ver `qa-backend/README.md`.

Defectos reales del sistema encontrados por el Centro de Pruebas QA. Un defecto se
registra cuando un caso da **FAIL funcional** y, al revisar la evidencia, la causa es
PhishShield (no la prueba ni el entorno). También se registran los defectos que aparecen
al medir la regresión de una corrección con el motor real (DEF-004). Los fallos de
infraestructura (servicio caído, sin conexión) no son defectos y no se registran aquí.

Severidad: **Crítica** (el sistema no se puede usar o expone datos), **Alta** (una
función principal da un resultado equivocado), **Media** (una función secundaria falla
o hay un rodeo), **Baja** (detalle de presentación o de texto).

Estado: **Abierto** → **En corrección** → **Corregido** → **Verificado** (el caso vuelve a
dar PASS en una ejecución posterior). También **Rechazado** (no era un defecto). Desde
DEF-005 se usa **Cerrado**: corregido, verificado con ejecuciones nuevas y con la evidencia
anotada en el propio defecto (fecha, commit y ejecuciones).

| Id | Caso | Severidad | Estado | Resumen |
|---|---|---|---|---|
| DEF-001 | TC-SAN-003 | Alta | Verificado | El typosquatting de BancoSol no se detecta: `bancosoI.com.bo` sale "seguro" |
| DEF-002 | TC-ROB-002 | Media | **Abierto** (plan para la versión 1.1.0) | El modelo de IA por sí solo no alcanza el recall mínimo (0,78 < 0,80): no reconoce typosquatting |
| DEF-003 | TC-REG-009 | Alta | Verificado | El Centro de Pruebas quedaba con una ejecución atascada "en curso" si la evidencia traía bytes nulos (PDF) |
| DEF-004 | Medición de regresión de V16 | Media | Verificado | Falso positivo: desde V16, `www.xangosol.com` (legítimo) sumaba 45 puntos por parecerse a "bancosol" |
| DEF-005 | Prueba de punta a punta de la separación del TQA | Media | **Cerrado** (2026-12-07, `7567641`) | Descargar un reporte justo al terminar la ejecución pisa el estado del correo, que queda "pendiente" |

---

## DEF-001 — El typosquatting de BancoSol no se detecta

| Campo | Valor |
|---|---|
| Caso que lo encontró | TC-SAN-003 (suite Sanity, tipo funcional) |
| Encontrado | 2026-11-24, ejecución de la suite Sanity contra `phishshield_qa` |
| Severidad | Alta: un phishing dirigido a clientes de un banco boliviano pasa como seguro (falso negativo) |
| Estado | **Verificado** (2026-11-24: corregido con V16; TC-SAN-003 y la suite completa volvieron a correr) |
| Componente | Motor de URL, regla `URL_TYPOSQUATTING`, datos de `entidades_suplantadas` |

**Pasos para reproducirlo**

1. Levantar el backend contra `phishshield_qa` y el servicio de IA.
2. Enviar `POST /api/analisis` con `{"url": "https://bancosoI.com.bo/login"}` (la "l" final
   de *bancosol* está cambiada por una "I" mayúscula, que en muchas fuentes se ve igual).
3. Ver el resultado.

**Resultado esperado:** `phishing`, con nivel de riesgo de 70 o más, porque el dominio
imita a `bancosol.com.bo` (Banco Solidario, BancoSol).

**Resultado obtenido:** `seguro`, nivel de riesgo **36,35**. Indicadores:
`URL_RUTA_SENSIBLE` (10) e `IA_MODELO_URL` (26,35: el modelo da 66 % de probabilidad de
phishing). No aparece `URL_TYPOSQUATTING`.

**Causa:** BancoSol no está en `entidades_suplantadas` (ni en `02_seed.sql` ni en ninguna
migración). La regla de typosquatting solo compara el dominio contra los dominios oficiales
de esa tabla (BNB, Banco Unión, Mercantil Santa Cruz, BISA, Ganadero, Tigo, Impuestos,
Entel, Segip y Ende), así que no tiene contra qué medir la distancia de `bancosoi.com.bo`.

**Corrección (2026-11-24, aprobada por el usuario):**

1. Migración `database/migraciones/V16__entidad_bancosol.sql` y la misma fila en
   `initdb/02_seed.sql`: BancoSol (`bancosol.com.bo`, tipo `banco`) en `entidades_suplantadas`
   y su dominio en la lista blanca, vinculado a la entidad.
2. La migración también escribe un `DOMINIO_AGREGADO` en `auditoria` (solo si insertó el
   dominio). Sin eso, la caché de 24 h seguía devolviendo el "seguro" calculado a las 10:38,
   porque `CambiosListasPort` solo mira esas filas.
3. Probada antes en bases temporales `prueba_v16` (base nueva y base existente, aplicada dos
   veces: idempotente) y borradas al terminar. Aplicada en `phishshield_qa` y en la base real
   (respaldo previo `respaldo_antes_v16.dump`).

**Medición previa con el motor real** (`ReglaTyposquatting` con y sin BancoSol, prueba temporal
no commiteada): sobre 235 448 URL (`ia/datos_evaluacion`, `qa_lote_robustez` y PhiUSIIL)
cambian solo dos: `bancosoI.com.bo` (lo buscado) y `www.xangosol.com`, **legítima** en PhiUSIIL,
que ahora suma 45 puntos ("xangosol" está a distancia 2 de la marca "bancosol"). Es un sitio
extranjero que no está en ningún conjunto boliviano. Se registró como **DEF-004** y se corrigió
con V17 (lista blanca, como `visa.com`).

**Verificación (2026-11-24, contra `phishshield_qa`):**

- TC-SAN-003 solo: **PASS**. Resultado `phishing`, riesgo **81,35** (antes `seguro`, 36,35):
  `URL_TYPOSQUATTING` 45 ("bancosoi.com.bo se parece a bancosol.com.bo (distancia 1)"),
  `IA_MODELO_URL` 26,35 y `URL_RUTA_SENSIBLE` 10.
- Suite completa de regresión (9 suites, 28 casos, 11:50-11:53): **27 PASS, 1 FAIL**
  (TC-ROB-002, que es DEF-002, con las mismas métricas que antes). TC-ROB-001 sigue con
  precisión y recall 1,0: agregar BancoSol no rompió ningún veredicto del lote.

---

## DEF-002 — El modelo de IA por sí solo no alcanza el recall mínimo

| Campo | Valor |
|---|---|
| Caso que lo encontró | TC-ROB-002 (suite Robustez del modelo IA, tipo no funcional) |
| Encontrado | 2026-11-24, ejecución de la suite Robustez IA contra `phishshield_qa` |
| Severidad | Media: el modelo es un componente del motor; el sistema completo (TC-ROB-001) sí cumple porque las reglas compensan |
| Estado | Abierto, con plan de corrección (ver abajo) |
| Componente | Servicio de IA (`ia/`, modelo `phishshield-url-ia` 1.0.0) |

**Pasos para reproducirlo**

1. Levantar el servicio de IA (`ia\.venv\Scripts\python.exe -m uvicorn servicio:app --port 8000`).
2. Ejecutar la suite *Robustez del modelo IA* desde el Centro de Pruebas (o enviar cada URL de
   `qa_lote_robustez` a `POST /predecir`).
3. Revisar la matriz de confusión de TC-ROB-002.

**Resultado esperado:** precisión y recall de 0,80 o más sobre las 80 URL del lote boliviano
(18 de phishing, 62 legítimas).

**Resultado obtenido:** precisión **0,8235**, recall **0,7778** (VP 14, FP 3, VN 59, FN 4), F1 0,80.

- Phishing no detectado (todos de la categoría *typosquatting*, 1 de 5 acertados):
  `bancounlon.com.bo` (p = 0,36), `www.bmcs.com.bo` (0,37), `blsa.com/banca` (0,19),
  `entel-bo.com/recarga` (0,20). El umbral del modelo es 0,5527.
- Legítimas marcadas como phishing: las tres URL de `bg.com.bo` (Banco Ganadero, p = 0,63).

**Causa probable:** el modelo solo mira caracteres del host (ver `ia/FICHA_MODELO.md`); un
typosquatting de una letra se parece demasiado al dominio real para que lo distinga, y el
dominio corto `bg.com.bo` se parece a los patrones de phishing del dataset de entrenamiento.
En el sistema completo, la regla `URL_TYPOSQUATTING` y la lista blanca cubren estos casos
(TC-ROB-001: precisión y recall 1,0).

**Decisión (2026-11-24, confirmada por el usuario): queda abierto; no se corrige en este
módulo.** Se corregirá en la versión 1.1.0 del modelo con el plan de abajo. No es razonable
hacerlo sin más porque:

- Los únicos ejemplos de typosquatting boliviano que existen están en los conjuntos de
  **evaluación** (`qa_lote_robustez` y `ia/datos_evaluacion/bolivia.csv`). Entrenar con ellos
  haría pasar TC-ROB-002 por fuga de datos, no porque el modelo mejore.
- Agregar al modelo una característica de "distancia a los dominios oficiales" lo ataría a la
  tabla `entidades_suplantadas` (habría que reentrenarlo cada vez que entra una entidad, como
  BancoSol en V16) y repetiría lo que ya hace `ReglaTyposquatting`. Se descarta.
- La ficha del modelo ya dice que no reemplaza la detección de typosquatting
  (`ia/FICHA_MODELO.md`, "Para qué sirve" y limitación 3), y en el sistema completo las reglas
  lo cubren (TC-ROB-001: precisión y recall 1,0).

**Plan de corrección** (modelo `phishshield-url-ia` 1.1.0):

1. Armar un conjunto de **entrenamiento** nuevo con variantes generadas de los dominios
   oficiales (cambio, omisión, duplicación y transposición de letras; homoglifos `l/I/1`,
   `o/0`, `rn/m`; guiones y sufijos `-bo`), más dominios `.bo` y `.com.bo` legítimos que no
   sean de entidades. Comprobar por dominio registrable que **ninguno** aparece en
   `qa_lote_robustez` ni en `ia/datos_evaluacion`.
2. Reentrenar con `entrenar.py` (semilla 42) agregando ese conjunto a PhiUSIIL, como versión 1.1.0.
3. Medir: en el conjunto de prueba de PhiUSIIL no debe perder más de 1 punto de precisión ni
   de recall frente a 1.0.0; y TC-ROB-002 debe dar precisión y recall de 0,80 o más **sin
   haber cambiado** `qa_lote_robustez`. Revisar también el falso positivo de `bg.com.bo`.
4. Si cumple: migración nueva que registre 1.1.0 como único modelo de URL activo (como V5 y
   V10), actualizar `FICHA_MODELO.md`, `reporte_metricas.md` y `metadata.json`, y volver a
   correr la suite Robustez IA. Si no cumple, el defecto queda abierto con la nueva medición.

Criterio para pasar a *Verificado*: TC-ROB-002 en PASS en una ejecución posterior, con el
lote de robustez sin cambios.

---

## DEF-003 — Una evidencia binaria dejaba la ejecución atascada "en curso"

| Campo | Valor |
|---|---|
| Caso que lo encontró | TC-REG-009 (suite Regression), en su primera ejecución real |
| Encontrado | 2026-11-24, fase 9, contra `phishshield_qa` |
| Severidad | Alta: una ejecución que queda activa bloquea todas las siguientes (solo se admite una a la vez) |
| Estado | **Verificado** (corregido en la fase 9 y la suite volvió a dar 9/9 PASS) |
| Componente | Centro de Pruebas QA: `ClienteApiQA` (evidencia de API) y `CorrerEjecucionUseCase` |

**Pasos para reproducirlo (antes de la corrección)**

1. Ejecutar la suite Regression con TC-REG-009, cuyo último paso descarga un PDF.
2. El cliente de API copiaba el cuerpo de la respuesta a la evidencia del paso; el PDF trae bytes
   nulos (`0x00`).

**Resultado esperado:** la ejecución termina (PASS o FAIL) y se puede lanzar otra.

**Resultado obtenido:** PostgreSQL rechazó el texto (`invalid byte sequence for encoding "UTF8":
0x00`), falló el guardado del avance y también el guardado final; la ejecución quedó `en_curso`
para siempre y la pantalla no dejaba lanzar otra hasta reiniciar el backend (al reiniciar,
`MarcarInterrumpidasAlArrancar` la marcó FALLIDA, como estaba previsto).

**Corrección:**

1. Causa: una respuesta binaria (PDF, imagen) se resume en la evidencia como
   `[contenido binario: N bytes, tipo]`, y el dominio quita el carácter nulo de cualquier texto
   antes de guardarlo (`Textos.opcional`).
2. Robustez: si el guardado final de una ejecución falla por cualquier motivo, se fuerza el estado
   FALLIDA con el motivo (`EjecucionRepositoryPort.marcarFallida`), para que nunca quede activa.
3. Pruebas de regresión: `CasosDeUsoQaTest.si_no_se_puede_guardar_el_final_la_ejecucion_queda_fallida_y_no_bloquea`
   y `JUnitEjecutorPruebasAdapterTest.las_respuestas_binarias_no_van_a_la_evidencia_y_el_caracter_nulo_se_limpia`.

---

## DEF-004 — Falso positivo de `xangosol.com` después de agregar BancoSol

| Campo | Valor |
|---|---|
| Cómo se encontró | Al medir la regresión de V16 (DEF-001) con el motor real, antes de aplicarla: `ReglaTyposquatting` con y sin BancoSol sobre 235 448 URL (`ia/datos_evaluacion`, `qa_lote_robustez` y PhiUSIIL) |
| Encontrado | 2026-11-24 |
| Severidad | Media: un sitio legítimo recibe un resultado equivocado ("sospechoso"), pero es un único dominio extranjero, fuera de los conjuntos bolivianos, y hay un rodeo (la lista blanca) |
| Estado | **Verificado** (corregido con V17 el 2026-11-24) |
| Componente | Motor de URL, regla `URL_TYPOSQUATTING` (caso 3: marca mal escrita), datos de `dominios_lista` |

**Pasos para reproducirlo (antes de V17)**

1. Base con V16 aplicada (BancoSol en `entidades_suplantadas`).
2. Enviar `POST /api/analisis` con `{"url": "https://www.xangosol.com"}`.

**Resultado esperado:** `seguro`. Es un sitio legítimo según PhiUSIIL (label 1).

**Resultado obtenido:** `URL_TYPOSQUATTING` aporta 45 puntos ("El dominio contiene 'xangosol',
muy similar a la marca 'bancosol' de BancoSol"), así que sale por lo menos `sospechoso`.

**Causa:** la marca `bancosol` tiene 8 letras, y la regla tolera hasta 2 cambios en marcas de 8 o
más letras (`toleranciaPara`). `xangosol` está a distancia 2 (b→x, c→g) y tiene el mismo largo.

**Corrección:** migración `V17__lista_blanca_xangosol.sql` y la misma fila en `02_seed.sql`:
`xangosol.com` en la lista blanca (sin entidad), igual que `visa.com` para `bisa.com`. No se
bajó la tolerancia de la regla: eso habría dejado de detectar imitaciones reales de marcas
largas. Como V16, escribe un `DOMINIO_AGREGADO` en `auditoria` para invalidar la caché.
Probada en bases temporales `prueba_v17` (base nueva y base existente, idempotente; borradas)
y aplicada en `phishshield_qa` y en la base real (respaldo previo `respaldo_antes_v17.dump`).

---

## DEF-005 — Descargar un reporte justo al terminar la ejecución pisa el estado del correo

| Campo | Valor |
|---|---|
| Cómo se encontró | Prueba de punta a punta de la separación del TQA (Etapa 4, 2026-12-06): un guion de Playwright descargó el PDF en el mismo instante en que terminó la ejecución `aeece66a` (suite E2E) |
| Encontrado | 2026-12-06, contra `phishshield_tqa` (TQA) y `phishshield_qa` (PhishShield) |
| Severidad | Media: falla una función secundaria (el registro del estado del correo). La ejecución, sus resultados y los reportes son correctos, pero la pantalla y la base dicen "Pendiente de envío" aunque el envío ya se resolvió (enviado, error o no configurado) |
| Estado | **Cerrado** (2026-12-07: corregido en el commit `7567641` y verificado con 3 ejecuciones nuevas; ver al final) |
| Componente | `qa-backend`: `ObtenerReporteUseCase` frente a `PublicarResultadosUseCase` (ya existía en el módulo dentro de PhishShield; no lo causó la separación) |

**Pasos para reproducirlo**

1. Levantar PhishShield contra `phishshield_qa` y el TQA (`levantar-qa-backend.ps1 -SinCorreo`
   y `qa-frontend`).
2. Ejecutar una suite corta (por ejemplo, E2E) desde `http://localhost:4300`.
3. En cuanto aparezca el botón **Reporte PDF**, pulsarlo sin esperar (Playwright lo hace en
   menos de 100 ms; a mano hace falta ser muy rápido, por eso es intermitente).
4. Consultar la ejecución: `SELECT estado_correo FROM qa_ejecuciones WHERE uuid_publico = '<id>';`.

**Resultado esperado:** `estado_correo = no_configurado` (o `enviado` / `error` si hay SMTP),
igual que cuando la descarga se hace unos segundos después.

**Resultado obtenido:** `estado_correo = pendiente`, con `ruta_reporte_pdf` y
`ruta_reporte_html` cargadas. Al repetir las mismas 4 suites con una pausa de 3 s antes de
descargar, las 4 quedaron en `no_configurado`.

**Causa:** la ejecución pasa a FINALIZADA (y la pantalla muestra los botones de reporte) antes
de que `PublicarResultadosUseCase` termine de generar los reportes y de guardar el estado del
correo. Si en ese intervalo llega `GET .../reporte.pdf`, `ObtenerReporteUseCase` lee la
ejecución todavía sin reportes y con el correo en `pendiente`, genera los reportes por su cuenta
y hace `ejecuciones.guardar(ejecucion)` con el objeto completo. Si ese guardado llega después
del de la publicación, sobrescribe el `estado_correo` (y `correo_enviado_en` o
`error_correo`) con los valores viejos. Además, los reportes se generan dos veces.

**Propuesta de corrección** (aprobada y aplicada el 2026-12-07, ver más abajo): que `ObtenerReporteUseCase` no guarde la
ejecución entera, sino solo las rutas de los reportes, con un método propio del puerto (por
ejemplo, `EjecucionRepositoryPort.registrarReportes(id, archivos)`, un `UPDATE` que solo toca
`ruta_reporte_pdf` y `ruta_reporte_html`). Prueba de regresión: un doble del repositorio en el
que la publicación guarda `no_configurado` y después el reporte se pide con la copia vieja; el
estado debe seguir en `no_configurado`.

**Ejecuciones con `estado_correo = pendiente` en `phishshield_tqa` (16)**: solo una es
atribuible a este defecto. Las otras 15 se explican por otras causas y se listan para que el
conteo no se confunda:

| Ejecución | Suite | Estado | Creada (hora de Bolivia) | Reportes | Causa |
|---|---|---|---|---|---|
| `464b17b3` | smoke | finalizada | 2026-11-24 00:31 | no | Anterior al envío de correo (fase 7, commit `d8dca75`, 01:38): nada actualizaba `estado_correo` |
| `2d518c51` | sanity | finalizada | 2026-11-24 00:32 | no | Ídem |
| `4a4b1f11` | regression | finalizada | 2026-11-24 00:32 | no | Ídem |
| `f64743fe` | integration | finalizada | 2026-11-24 00:32 | no | Ídem |
| `856cac96` | regression | fallida | 2026-11-24 00:33 | no | Ídem |
| `0b9a3b71` | sanity | finalizada | 2026-11-24 00:44 | sí | Ídem |
| `3aed3a8f` | smoke | finalizada | 2026-11-24 01:04 | sí | Ídem |
| `c20e9b94` | regression | finalizada | 2026-11-24 01:04 | sí | Ídem |
| `39d56f98` | e2e | finalizada | 2026-11-24 01:04 | sí | Ídem |
| `4ee26fb1` | smoke | finalizada | 2026-11-24 01:05 | sí | Ídem |
| `0f43b019` | performance | finalizada | 2026-11-24 01:14 | sí | Ídem |
| `f768f6aa` | estres | finalizada | 2026-11-24 01:14 | sí | Ídem |
| `3f91c6d3` | soak | finalizada | 2026-11-24 01:15 | sí | Ídem |
| `4c722d14` | robustez_ia | finalizada | 2026-11-24 01:17 | sí | Ídem |
| `d0608552` | regression | fallida | 2026-11-24 10:29 | no | Ejecución atascada por DEF-003 y marcada FALLIDA al reiniciar: `MarcarInterrumpidasAlArrancar` no actualiza el estado del correo (observación aparte, no forma parte de este defecto) |
| **`aeece66a`** | **e2e** | **finalizada** | **2026-12-06 23:35** | **sí** | **DEF-005** (reporte descargado en el mismo instante en que terminó) |

Criterio para pasar a *Verificado*: con la corrección aplicada, repetir el paso 3 con el guion
de Playwright (descarga inmediata) en las suites E2E, Smoke y Sanity, y que las tres queden con
el estado de correo correcto.

**Corrección (2026-12-07, commit `7567641`, rama `feature/correcciones-defensa`):**

1. `EjecucionRepositoryPort.registrarReportes(uuid, archivos)`: en `EjecucionJdbcAdapter` es un
   `UPDATE qa_ejecuciones SET ruta_reporte_pdf = :pdf, ruta_reporte_html = :html WHERE uuid_publico = :uuid`.
   No toca `estado_correo`, `correo_enviado_en` ni `error_correo`.
2. `ObtenerReporteUseCase` usa ese método en lugar de `guardar(ejecucion)`.
3. Prueba de regresión `ReportesQaTest.descargar_justo_al_terminar_no_pisa_el_estado_del_correo`:
   el doble del repositorio entrega a la descarga la copia vieja (sin reportes, correo
   `pendiente`) y en ese instante deja que la publicación termine. Con el código anterior falla
   (`expected: <NO_CONFIGURADO> but was: <PENDIENTE>`, comprobado restaurándolo de forma temporal);
   con la corrección pasa. `qa-backend`: 141 pruebas en verde.

Queda una observación menor, aparte de este defecto: si la descarga llega antes que la
publicación, los reportes se pueden generar dos veces (los dos procesos escriben los mismos
archivos). No cambia ningún dato.

**Verificación (2026-12-07, 01:45–01:50, hora de Bolivia):** PhishShield contra `phishshield_qa`
(`levantar-backend-qa.ps1`) y el TQA con `levantar-qa-backend.ps1 -SinCorreo`. En lugar del guion
de Playwright se usó uno equivalente por API (la pantalla llama a la misma ruta): consulta la
ejecución cada 50 ms y, en cuanto deja de estar activa, pide `GET .../reporte.pdf`; 5 s después
lee la fila en `phishshield_tqa`. En las tres ejecuciones la descarga cayó dentro de la ventana
del defecto: al detectar el fin, el correo todavía figuraba `pendiente`.

| Suite | Ejecución | Resultado | Correo al detectar el fin | Descarga del PDF | `estado_correo` en la base | Reportes |
|---|---|---|---|---|---|---|
| E2E | `4b56bbf3` | aprobada | pendiente | 1 433 734 bytes, 2 725 ms | **no_configurado** | PDF y HTML |
| Smoke | `6f036631` | aprobada | pendiente | 1 630 808 bytes, 2 291 ms | **no_configurado** | PDF y HTML |
| Sanity | `30d40b2d` | aprobada | pendiente | 11 302 bytes, 61 ms | **no_configurado** | PDF y HTML |

Antes de la corrección, la misma situación dejaba `estado_correo = pendiente` (ejecución
`aeece66a`). Estado: **Cerrado**.
