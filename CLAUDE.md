# PhishShield Bolivia — notas para Claude

Proyecto universitario de detección de phishing. El usuario es estudiante, viene de C# básico
y no tiene experiencia previa en Java: respóndele en español sencillo.

## Reglas de trabajo (permanentes)

1. **Pedir aprobación solo antes de:** borrar datos, cambiar el esquema de la base, agregar o
   actualizar dependencias, o cambiar algo fuera de lo acordado. Lo demás se hace de corrido,
   con un resumen al final de cada commit. Si aparece un problema fuera de lo acordado, se
   reporta y se propone la solución.
2. **Equivalencias con C#:** cuando aparezca un concepto nuevo de Java o Spring, da su
   equivalente en C#/.NET en una línea (por ejemplo: `@Bean` ≈ registrar un servicio con
   `builder.Services.AddSingleton(...)`; `Optional<T>` ≈ un `T?` que obliga a revisar si viene vacío).
3. **Ramas y commits:** trabajar en ramas `feature/nombre-corto`; `main` siempre debe levantar.
   Commits en español y en imperativo.
4. **Dominio limpio:** ningún archivo dentro de un paquete `domain/` puede importar
   `org.springframework` ni `jakarta.persistence` (el docente lo verifica). Comprobarlo con
   `git grep -nE "import (org\.springframework|jakarta\.persistence)" -- "backend/src/main/java/**/domain/**" "qa-backend/src/main/java/**/domain/**"`,
   que no debe devolver nada.
5. **Código para revisar:** mostrar el archivo o el método completo, nunca fragmentos sueltos.
6. **Secretos:** nunca subir contraseñas ni claves; van en `.env` (ignorado por git) o en
   variables de entorno.
7. **Pruebas en vivo sin ensuciar la base real:** las mediciones y pruebas en vivo se hacen en
   una base temporal (`CREATE DATABASE prueba_…` dentro del contenedor, con `01_schema.sql` +
   `02_seed.sql` y las migraciones; se borra al terminar). Si es inevitable usar la base real:
   - marcar todas las URL de la prueba con un parámetro propio y único, por ejemplo
     `?m=<prueba>-<fecha>`, para poder encontrarlas después;
   - al terminar, proponer un script de limpieza que filtre solo por esa marca, dentro de una
     transacción y mostrando los conteos antes del `COMMIT`. No ejecutarlo sin aprobación.
   Recordar que cada análisis no seguro crea una alerta (`alertas`), y que eso afecta a los
   reportes y al dashboard.

## Estructura

- `backend/`: Spring Boot 4.1 + Java 25, Maven Wrapper (`mvnw.cmd`).
- `frontend/`: Angular 22 + TypeScript 6, pruebas con Vitest.
- `database/`: PostgreSQL 18 en Docker (contenedor `phishshield-db`).
  - `initdb/01_schema.sql` (13 tablas; sin educación desde V21), `initdb/02_seed.sql` e `initdb/03_vistas_panel_admin.sql`
    (vistas del panel, igual que V8): solo corren con el volumen vacío. `04_qa.sql` se quitó al
    separar el centro de pruebas (2026-12-06).
  - `migraciones/V<n>__*.sql`: cambios para bases que ya existen.
- `qa-backend/` y `qa-frontend/`: **PhishShield TQA**, el centro de pruebas como sistema aparte
  (ver la sección "PhishShield TQA" más abajo). No forman parte de PhishShield.

## Arquitectura hexagonal del backend

Paquete `bo.phishshield.backend`, organizado por verticales: `analisis`, `empresa`, `usuario`, `panel`,
`historial`, `alerta`, `listas`, `auditoria`, `reporte` y `shared` (ver `docs/guia-modulo-admin.md`).
Cada vertical se divide así:

| Capa | Qué va ahí | Reglas |
|---|---|---|
| `domain/model` | Entidades, records, enums y excepciones de negocio | Sin Spring ni JPA (regla 4) |
| `domain/service` | Lógica pura, como las reglas `Regla*` del motor | Sin Spring ni JPA (regla 4) |
| `domain/port/out` | Interfaces de salida (`*RepositoryPort`) | Sin Spring ni JPA (regla 4) |
| `application` | Casos de uso (`*UseCase`) y comandos (`Comando*`) | **Sin anotaciones de Spring** |
| `infrastructure/config` | Clases `@Configuration` que crean los casos de uso con `@Bean` | |
| `infrastructure/persistence` | `*Entity` (sin Lombok en `analisis`), `*JpaRepository`, `*PersistenceAdapter`; consultas con filtros en `*JdbcAdapter` (JdbcClient) | |
| `infrastructure/web` | Controladores, DTOs y `*ExceptionHandler` | Los handlers llevan `@Order(HIGHEST_PRECEDENCE)` |
| `infrastructure/ia` | Cliente HTTP (RestClient) hacia el servicio de IA | Si falla: `log.warn` y `Optional.empty()` |

Otros puntos del diseño:
- La API expone siempre `uuid_publico` como `id`, nunca el BIGINT interno.
- Motor de URL:
  - Los pesos se leen de la tabla `reglas_deteccion`.
  - Una regla en Java sin fila en la base aporta 0 puntos. `VerificacionReglasAlArrancar` lo avisa con un `WARN` al arrancar.
  - Las reglas sin estado van en `AnalisisConfig.reglasUrlBase()`. Typosquatting, hosting con marca y lista negra se arman en cada ejecución dentro de `AnalizarUrlUseCase`.
  - Reglas activas (V19, 2026-12-07): IP literal 30 (también decimal, hexadecimal, octal e IPv6, vía `DireccionIp`),
    sin HTTPS 8, typosquatting 45, TLD 12, subdominios 10, lista negra 70, ruta sensible 10,
    `URL_HOSTING_MARCA` 50, `URL_USERINFO` 45, `URL_HOMOGLIFO` 40, `URL_ACORTADOR` 15 e IA 40.
    Las 7 reglas sin código (`TXT_*`, `MAIL_*`, `IMG_LOGO_ALTERADO`, `URL_DOMINIO_NUEVO`) están inactivas (V21).
  - `UrlAnalizada`: antepone `https://` si falta el esquema (exige un punto en el host), convierte
    dominios Unicode con `IDN.toASCII`, separa userinfo y puerto, y da `getNormalizada()` (la caché y
    la IA usan esa forma). Los sufijos públicos y los hosting gratuitos están en `SufijosPublicos`
    (lista propia, sin Guava).
  - Medición del sistema completo: `ia/medir_sistema.py` (por la API) y `ia/datos_evaluacion/medicion_sistema.md`
    (20/26 → 26/26 detectadas, 0 FP; el conjunto no es independiente de las reglas).
  - Umbrales: sospechoso desde 40, phishing desde 70. El frontend muestra el puntaje con un
    decimal truncado (pipe `puntaje`): 69,64 se ve 69,6.
  - La caché de análisis dura 24 h, pero un análisis anterior al último cambio de listas
    (filas `DOMINIO_*` en `auditoria`, vía `CambiosListasPort`) ya no se reutiliza.
  - Si la caché la pide otro usuario u otra empresa, se guarda una fila nueva a su nombre con
    los indicadores copiados (`Analisis.reutilizando`), con su propia alerta si no es segura. La
    vigencia se mide desde `calculado_en` (V11), para que una copia no la renueve.
  - La caché busca primero la fila del mismo solicitante (`buscarPorHashDe`; A-B-A deja 2 filas)
    y el hash es de la URL normalizada. Los 4 análisis de ejemplo de la semilla tienen más de 30
    días y `calculado_en` lleno (V20): nunca se reutilizan.
- Modelo de IA (`ia/`, ver `ia/FICHA_MODELO.md`):
  - Solo mira el host: PhiUSIIL tiene sesgos de ruta y https (las legítimas no tienen ruta) y de IP (todas phishing).
  - Indicador `IA_MODELO_URL`: aporte = probabilidad × peso (40), solo si supera el umbral del modelo.
    Desde una probabilidad de 0,90 el aporte es como mínimo 40 (piso; elegido frente a pesos 45 y 50).
  - No se consulta para IP literales ni para dominios de la lista blanca (comparación exacta por dominio registrable).
  - Si el servicio no responde en 2 s, el análisis sigue solo con las reglas.
  - El dataset y `modelo.joblib` no van a git; se regeneran con `descargar_datos.py` y `entrenar.py`.
- Las pruebas de dominio y de casos de uso usan dobles en memoria, sin Spring.
- Autenticación (JWT HS256 con Nimbus, BCrypt):
  - Roles en el dominio (`shared/domain/model/Rol`): ADMIN, ADMIN_EMPRESA y USUARIO. En la base
    se guardan como `admin`, `empresa` y `usuario`; el valor `analista` no se usa.
  - Reglas por ruta en `shared/infrastructure/security/SeguridadConfig`. Los casos de uso
    reciben `UsuarioActual` y filtran con `AlcanceDatos`: ADMIN ve todo, ADMIN_EMPRESA solo su
    empresa y USUARIO recibe 403.
  - En cada petición, `JwtUsuarioActualConverter` relee al usuario de la base, así que el rol y
    el estado del token no se usan para decidir permisos.
  - Tokens: el JWT dura 15 min. El de refresco es aleatorio, dura 7 días, se rota en cada uso y
    en `sesiones` solo se guarda su SHA-256. La revocación es atómica
    (`UPDATE … WHERE id = ? AND NOT revocada`); si llega un refresco ya revocado, o si otra petición
    ganó la revocación, se revocan todas las sesiones del usuario.
  - Bloqueo temporal: 5 contraseñas incorrectas seguidas bloquean la cuenta 15 min
    (`usuarios.bloqueado_hasta`, V22); el login responde 423 con `Retry-After`. Con un email
    inexistente se compara contra un hash BCrypt de relleno (`hashDeRelleno`).
  - Límite por IP en memoria (`LimitePeticionesFilter`): 20 por minuto por ruta para
    `POST /api/auth/login`, `/api/auth/registro` y `POST /api/analisis` sin token; luego 429.
    `LIMITE_PETICIONES_POR_MINUTO` lo cambia; `levantar-backend-qa.ps1` lo pone en 100000.
  - `GET /api/analisis/{id}` sin token (o de otro usuario) devuelve el dominio y `url = null`; la
    URL completa solo para el dueño o el ADMIN.
  - Los accesos (`LOGIN_EXITOSO`, `LOGIN_FALLIDO`, `LOGOUT`) se escriben en `auditoria`.
  - Las acciones administrativas también (`shared/domain/port/out/AuditoriaPort`, acciones en
    `AccionAuditoria`). Si falla la escritura: `log.warn` y la acción no se deshace.
  - `/api/admin/auditoria/**`, `/api/admin/dominios/**` y `/api/admin/entidades/**` son solo
    ADMIN (y los casos de uso lo repiten con `AlcanceDatos.soloPlataforma`).
- Panel de administración:
  - Paginación: `shared/domain/model/Pagina` + `SolicitudPagina` (máximo 100), JSON `PaginaResponse`.
  - Un dato fuera del alcance de un ADMIN_EMPRESA responde 404, igual que uno inexistente.
  - Alertas: las transiciones válidas viven en `alerta/domain/model/EstadoAlerta`.
  - Listas: "eliminar" es `activo = false`; nunca se borran filas de `dominios_lista`.
  - Una empresa desactivada no recibe usuarios nuevos; sus usuarios actuales siguen entrando.
  - `POST /api/analisis` sigue siendo público. Con token, el análisis queda a nombre del
    usuario; los ids del cuerpo se ignoran.
  - Reportes por empresa (HU-17, vertical `reporte`, `/api/admin/reportes`, pantalla `/admin/reportes`):
    los totales se calculan desde `analisis`/`alertas` en el período (días en hora de Bolivia,
    máximo 366, sin fechas futuras). Uno solo por empresa y período: regenerar recalcula
    (upsert sobre `uq_reportes_periodo`). ADMIN elige la empresa; ADMIN_EMPRESA siempre la suya
    (otra responde 404). Se audita como `REPORTE_GENERADO`. PDF con OpenPDF.
- Hash de una contraseña para la base: `backend/herramientas/GenerarHashBcrypt.java` (ver su
  comentario). Lee la contraseña por teclado y no la muestra.

## PhishShield TQA (centro de pruebas, sistema aparte)

Desde el 2026-12-06 el Centro de Pruebas no es parte de PhishShield: es **PhishShield TQA**, que
lo prueba desde afuera **solo por HTTP**. Bitácoras: `qa-backend/docs/PROGRESO_QA.md` (detallada)
y `qa-backend/docs/PROGRESO_TQA.md` (vista de conjunto, §7 = la separación); leerlas antes de
tocarlo. Plan, matriz, defectos e informe en `qa-backend/docs/`. README: `qa-backend/README.md`
y `qa-frontend/README.md`.
- `qa-backend/`: Spring Boot 4.1 + Java 25, puerto **8090**, paquete `bo.phishshield.qa` con las
  verticales `pruebas` (el módulo), `auth` (login) y `shared`. Misma arquitectura hexagonal y
  regla 4. Base propia **`phishshield_tqa`** (`qa-backend/database/`: `01_esquema.sql` sacado
  con `pg_dump`, `02_semilla.sql` en ASCII con `U&'...'`).
- `qa-frontend/`: Angular 22, puerto **4300**; la URL del API sale solo de
  `src/environments/environment.ts`. Login, `authGuard`, `invitadoGuard` e interceptor JWT.
- Login: un solo administrador por variables (`QA_ADMIN_USUARIO`, `QA_ADMIN_HASH` en BCrypt) y JWT
  HS256 con emisor `phishshield-tqa` (un token de PhishShield no sirve). Sin token de refresco
  (dura `QA_JWT_DURACION`, 2 h). No hay roles: `AlcanceDatos` no existe en el TQA.
- API `/api/qa/**` (todo exige sesión) y `/api/auth/login`.
- **Protección:** `QA_BASE_URL` y `QA_FRONTEND_URL` deben estar en `QA_URLS_PERMITIDAS`; si no,
  la ejecución responde 409 y el ejecutor no corre ningún caso. La pantalla muestra el destino y
  pide confirmación antes de cada ejecución. PhishShield se levanta contra `phishshield_qa`.
- Ejecuta pruebas reales con el JUnit Platform Launcher, un caso por vez, en un pool `@Async` de un
  hilo (`PlanificadorEjecucionAsync`). Una sola ejecución activa (índice único parcial en la base).
- Los casos viven en `src/main`, en `pruebas/infrastructure/ejecutor/casos/{api,ui,carga}`, con
  `@Test @CasoQA("TC-...")`; al agregar una clase se suma a `RegistroCasosQA.CLASES`. Los
  metadatos (objetivo, datos, esperado) están en `qa_casos` de `phishshield_tqa`, no en el código.
- Tipificación: solo **tipo** (funcional / no funcional) y **suite**. Nunca "positivo/negativo".
- Estados: `AssertionError` → FAIL funcional; sin conexión o `FalloInfraestructuraException`
  → FAIL de infraestructura; `CasoNoEjecutableException` (falta configuración) → NOT_RUN; otra
  suposición no cumplida → SKIPPED.
- La evidencia de API se enmascara (contraseña, tokens, `Authorization`). Las capturas de Playwright
  van en `qa-backend/qa-evidencias/{id}/capturas/` y los reportes en `qa-backend/qa-evidencias/{id}/`
  (ignorada por git; ahí se copiaron también las evidencias históricas de `backend/qa-evidencias/`).
- Al terminar: PDF detallado (OpenPDF) + HTML resumido; correo opcional con `MAIL_*`; asistente
  de IA opcional con `ANTHROPIC_API_KEY` (Messages API por HTTP, nunca decide PASS/FAIL).
- Asistente con proveedor gratuito (2026-12-08): `QA_IA_PROVEEDOR=openai` + `QA_IA_API_URL` y `QA_IA_MODELO` (obligatorios) + `QA_IA_CLAVE` (opcional) usa `AsistenteOpenAiCompatibleAdapter` (Groq, Ollama, Gemini); `claude` es el valor por defecto y otro valor lo apaga (`AsistenteApagadoAdapter`); `QaConfig` elige y los textos comunes están en `InstruccionesAsistente`. **Nunca mostrar ni commitear `QA_IA_CLAVE`.**
- Si se cambia el catálogo (`qa_casos`): cambiar `qa-backend/database/initdb/02_semilla.sql`
  (ASCII con `U&'...'`) y `phishshield_tqa` con el mismo SQL. `RegistroCasosQATest` revisa que
  cada `@CasoQA` exista en `02_semilla.sql`. Ya no se hacen migraciones de PhishShield para esto.

## Ejecutar

- **Backend:** `.\mvnw.cmd test` dentro de `backend/`. La prueba `contextLoads` necesita la base levantada y la variable `DB_PASSWORD`.
- **Frontend:** dentro de `frontend/`, `npm test -- --watch=false` y `npm run build`.
- **`DB_PASSWORD`:** es el valor de `POSTGRES_PASSWORD` en `database/.env`.
  - Si ese archivo no existe (pasó en esta máquina), tómala del contenedor sin imprimirla:
    `$env:DB_PASSWORD = (docker exec phishshield-db printenv POSTGRES_PASSWORD)`
  - **Nunca la muestres, nunca la escribas en un archivo y nunca la commitees.**
- **`JWT_SECRET`:** el backend no arranca sin ella (mínimo 32 caracteres). Las pruebas usan un
  secreto falso de `src/test/resources/config/application.yaml`. Para levantar el backend en
  una sesión, genérala al azar sin imprimirla:
  `$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); $env:JWT_SECRET = [Convert]::ToBase64String($b)`

- **PhishShield TQA:** `qa-backend\herramientas\levantar-qa-backend.ps1` (8090; `-SinCorreo` para no
  enviar correos) y `qa-frontend` con `$env:PORT = "4300"; npm start`. Antes: PhishShield con
  `backend\herramientas\levantar-backend-qa.ps1` (contra `phishshield_qa`), su frontend en 4200 y la IA
  en 8000. Pruebas: `.\mvnw.cmd test` en `qa-backend/` (`contextLoads` necesita `phishshield_tqa` y
  `QA_DB_PASSWORD`; el script la toma del contenedor) y `npm test -- --watch=false` + `npm run build`
  en `qa-frontend/`.
- **Variables del TQA** (en `qa-backend/.env`, ignorado; ejemplo en `qa-backend/.env.example`;
  `levantar-qa-backend.ps1` las lee): `QA_ADMIN_USUARIO`, `QA_ADMIN_HASH` (los crea
  `crear-admin-tqa.ps1`, que deja además `QA_ADMIN_CONTRASENA_INICIAL`), `QA_JWT_SECRET`,
  `QA_BASE_URL`, `QA_FRONTEND_URL`, `QA_URLS_PERMITIDAS`, `QA_TEST_USER`, `QA_TEST_PASSWORD` (los crea
  `crear-usuario-qa.ps1`), `QA_IA_URL`, `QA_AMBIENTE`, `QA_EVIDENCIAS_DIR`, `QA_DB_*`. Opcionales:
  `MAIL_*` (correo) y `ANTHROPIC_API_KEY`, `QA_IA_MODELO` (asistente). **Nunca mostrar ni commitear
  `QA_ADMIN_HASH`, `QA_ADMIN_CONTRASENA_INICIAL`, `QA_JWT_SECRET`, `QA_TEST_PASSWORD`,
  `MAIL_PASSWORD` ni `ANTHROPIC_API_KEY`.** El backend ya no usa variables QA, pero el `backend/.env`
  local de esta máquina todavía tiene `QA_*` y `MAIL_*` de antes de la separación (pendiente: que el
  usuario los quite; no se tocan por tener secretos).
- **Cobertura:** `.\mvnw.cmd test` genera `target/site/jacoco/index.html` en `backend/` y en
  `qa-backend/`. Al 2026-12-07: PhishShield 331 pruebas, 63,3 % de líneas (68,7 % de ramas);
  TQA 142 pruebas, 70,6 %. Frontend 106, qa-frontend 50, IA 24 (pytest muestra 1 advertencia de
  Starlette por `httpx`, de una dependencia).
- **CI:** `.github/workflows/ci.yml` corre, para `backend/` y `qa-backend/`, `mvnw test -Dtest='*Test'`
  (así quedan fuera `contextLoads` y los casos falsos del ejecutor); `npm test` y `npm run build` en
  `frontend/` y `qa-frontend/`; y `pytest` en `ia/`.

## Migraciones

- Van numeradas (`V2`, `V3`, `V4`…), son idempotentes (`ON CONFLICT DO NOTHING`, `UPDATE … WHERE`) y nunca borran datos
  (excepciones autorizadas: V18 y V21, que borran tablas; siempre con respaldo previo).
- Se prueban antes en una base temporal `prueba_*` (copia con `pg_dump | pg_restore` o instalación
  nueva desde `initdb/`) y después se aplican a `phishshield_qa` y a `phishshield`.
- Todo cambio de datos se escribe en dos lugares: en `02_seed.sql` y en una migración nueva. La tabla de migraciones de `database/README.md` también se actualiza.
- Los archivos de migración van **solo en ASCII**: PowerShell 5.1 convierte los acentos en `?` al pasarlos por la tubería.
- Cómo aplicarlas en PowerShell, que no admite `<` (desde la raíz del repo):
  `Get-Content database\migraciones\V4__ajuste_reglas_y_lista_blanca.sql | docker exec -i phishshield-db psql -U phishshield -d phishshield`

## Problemas conocidos de este entorno

- **Commits desde PowerShell 5.1:** las comillas dobles dentro del mensaje rompen `git commit -m`, y el commit falla sin avisar. Haz los commits desde Bash con `git commit -F archivo`.
- **Mensajes rojos en PowerShell:** git escribe en stderr y PowerShell 5.1 lo muestra como `NativeCommandError` aunque el comando haya funcionado. Revisa el resultado real.
- **`docker compose ps` sale vacío en `database/`:** el contenedor se creó desde la carpeta vieja `C:\proyectos\phishshield-db`. Usa `docker ps`.
- **Puerto del frontend:** en las sesiones de Claude existe `PORT=0`, y por eso `ng serve` elige un puerto al azar en lugar del 4200.
  Ni siquiera `--port 4200` lo evita: hay que hacer antes `$env:PORT = "4200"`. El CORS del backend solo admite `localhost:4200`.
- **Tubería de PowerShell 5.1 hacia programas nativos:** antepone un BOM al texto (`"x" | java ...`
  recibe `﻿x`). `GenerarHashBcrypt` ya lo descarta; tenerlo en cuenta con otras herramientas.
- **`System.console()` en Java 22+:** ya no es `null` aunque la entrada venga redirigida; usar `isTerminal()`.
- **Contraseña pública:** la de la base es el valor por defecto de `docker-compose.yml` y ya está en el historial público. Está pendiente rotarla.
- **V9 aplicada en la base real (2026-11-10)**, con respaldo previo en `respaldo_antes_v9.dump`
  (raíz del repo, ignorado por git; restaurar con `pg_restore`).
- **V10 y V11 aplicadas en la base real (2026-11-16)**. Antes de V11 se guardó
  `respaldo_antes_v11.dump` (mismo lugar). Sin V11 el backend no arranca (`ddl-auto: validate`).
- **V12 aplicada en la base real (2026-11-17)**, con respaldo previo en `respaldo_antes_v12.dump`.
- **La base real tiene 13 tablas** desde el 2026-12-07, igual que una instalación nueva y que
  `phishshield_qa` (comparado: 370 objetos de esquema iguales).
- **Base `phishshield_qa`** (mismo contenedor, creada el 2026-11-17): la base de PhishShield que
  prueba el TQA, para no ensuciar la real. Se levanta el backend contra ella con
  `backend\herramientas\levantar-backend-qa.ps1` (pone `DB_URL`). Cómo recrearla: `database/README.md`.
  El admin tiene la misma contraseña que en la base real (se copió el hash).
- **Base `phishshield_tqa`** (mismo contenedor, creada el 2026-12-06): la del TQA. Datos copiados de
  `phishshield_qa` (61 ejecuciones) más las 2 de `phishshield`; conteos en
  `qa-backend/database/README.md`. Respaldos previos: `C:\respaldos-phishshield\*-antes-qa-separado-20261206-2258.dump`.
- **V18 aplicada (2026-12-07)** en `phishshield` y `phishshield_qa` (respaldos
  `C:\respaldos-phishshield\*-antes-v18-20261207-0035.dump`): las tablas `qa_*` solo viven en `phishshield_tqa`.
- **V19 a V22 aplicadas (2026-12-07)** en `phishshield_qa` y en `phishshield` (respaldo de la real:
  `phishshield-antes-v19-v22-20261207-0138.dump`). Sin V22 el backend no arranca (`ddl-auto: validate`).
- La rama `feature/quitar-educacion` quedó obsoleta: V21 hace lo mismo. No se fusiona.
- **V13 a V17 aplicadas en la base real y en `phishshield_qa` (2026-11-24)**, con respaldos previos
  `respaldo_antes_v13.dump`, `_v16` y `_v17` (raíz del repo, ignorados). Todos los `.dump` tienen
  además una copia en `C:\respaldos-phishshield`.
- **Una migración que cambie listas debe escribir un `DOMINIO_*` en `auditoria`** (como V16):
  si no, la caché de 24 h sigue devolviendo análisis calculados con las listas viejas.
- **Usuario `qa.admin@phishshield.bo`** existe solo en `phishshield_qa` (lo crea
  `qa-backend\herramientas\crear-usuario-qa.ps1`); su contraseña está en `qa-backend\.env`.
- **Administrador del TQA `tqa.admin@phishshield.bo`**: solo existe en `qa-backend\.env`
  (`QA_ADMIN_HASH`); su contraseña inicial está en `QA_ADMIN_CONTRASENA_INICIAL` del mismo archivo.
- **DEF-005 cerrado (2026-12-07, `7567641`)**: `ObtenerReporteUseCase` solo guarda las rutas de los
  reportes (`registrarReportes`), así que descargar un reporte al terminar ya no pisa `estado_correo`.
- **Límite por IP y pruebas en vivo:** con el valor normal (20 por minuto) un guion que analice
  muchas URL sin token recibe 429. Para el TQA usar `levantar-backend-qa.ps1` (lo sube); para
  probar el límite, levantar el backend sin `LIMITE_PETICIONES_POR_MINUTO`.
- **Lote de robustez del TQA:** 90 URL (10 casos difíciles agregados el 2026-12-07).
- **Usuarios de prueba en `phishshield_qa`:** `prueba.s3.etapa4-20261207@phishshield.bo` (quedó
  bloqueado 15 min) y `prueba.s5.etapa4-20261207@phishshield.bo`, de la prueba en vivo de S3/S5.
- **Playwright:** Chromium se descarga una vez (`com.microsoft.playwright.CLI install chromium`) en
  `%LOCALAPPDATA%\ms-playwright`. Un `Playwright.create()` sin `PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD=1`
  descarga además Firefox y WebKit.
- **Presupuesto de CSS:** Angular avisa si el CSS de un componente pasa de 4 kB; en el Centro de
  Pruebas (hoy `qa-frontend`) se resolvió separando `detalle-caso.ts`, no subiendo el límite.
- **Defectos** encontrados por el Centro de Pruebas: DEF-002 (el modelo solo no detecta
  typosquatting) sigue abierto, con plan para el modelo 1.1.0 (con el lote de 90 URL, TC-ROB-002
  da recall 0,81 y pasa, pero por el cambio de lote, no del modelo). DEF-001 (BancoSol, V16), DEF-003
  (evidencia binaria) y DEF-004 (falso positivo de `xangosol.com`, V17) están verificados y DEF-005
  cerrado. Ver `qa-backend/docs/REGISTRO_DEFECTOS.md`; no se corrigen sin aprobación.
- **`maria.quispe@andina.bo` (ADMIN_EMPRESA)** tiene una contraseña de prueba solo en
  `phishshield_qa` (2026-11-24); se le dio al usuario en el chat y no está en ningún archivo.
- **Asistente de IA del Centro de Pruebas:** probado solo con pruebas automáticas; la prueba con la
  API real sigue pendiente porque no hay `ANTHROPIC_API_KEY`.
- **Python:** `python` del sistema abre la Microsoft Store. Las pruebas de la IA se corren con el
  entorno virtual: dentro de `ia/`, `.\.venv\Scripts\python.exe -m pytest`.
- **Git Bash convierte rutas** como `/tmp/x` en rutas de Windows al pasarlas a `docker exec`.
  Usar PowerShell o anteponer `MSYS_NO_PATHCONV=1`.

## Convenciones

- Commits en español y en imperativo, por ejemplo `Agregar validación de URL en el adaptador REST`.
- Una rama `feature/nombre-corto` por tarea; antes de empezar, revisar `git status` (si hay cambios sin commitear, preguntar).
- Antes de proponer un merge a `main`: `mvnw test` y `npm test` (en PhishShield y en el TQA) y
  `pytest` (en `ia/`) deben pasar.
- **Nunca hacer push ni merge a `main` sin preguntar.**
- **Nunca ejecutar `docker compose down -v`** ni nada que borre datos de la base.
- No afirmar que algo funciona sin haberlo ejecutado.
- Para calcular puntajes, usar el motor real con una prueba temporal que no se commitea, nunca cálculos a mano.
