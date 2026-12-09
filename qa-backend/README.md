# PhishShield TQA — qa-backend

API del **centro de pruebas** que prueba PhishShield **desde afuera**. Es un sistema aparte:
no comparte código ni base con PhishShield y solo habla con él por HTTP. La pantalla es
[`qa-frontend/`](../qa-frontend/README.md).

- Spring Boot 4.1 + Java 25 (las mismas versiones que `backend/`), puerto **8090**.
- Base propia **`phishshield_tqa`**, en el mismo contenedor `phishshield-db`
  ([`database/README.md`](database/README.md)).
- 28 casos: Rest Assured contra la API de PhishShield, Playwright (Chromium headless)
  contra su frontend, un generador de carga propio y el lote de robustez del modelo de IA.
- Al terminar cada ejecución genera un PDF detallado (OpenPDF) y un HTML resumido. Si hay
  SMTP los envía por correo, y tiene un asistente de IA opcional (Claude) que nunca decide
  PASS ni FAIL.

## Cómo se relaciona con PhishShield

```
qa-frontend (4300) ──JWT──> qa-backend (8090) ──> phishshield_tqa
                                 │
                                 ├─ Rest Assured ──> PhishShield API (QA_BASE_URL, 8080) ──> phishshield_qa
                                 └─ Playwright ────> PhishShield web (QA_FRONTEND_URL, 4200)
```

Las pruebas **crean datos** en el sistema probado (empresas, análisis, alertas), así que
PhishShield se levanta **contra `phishshield_qa`** con
`backend\herramientas\levantar-backend-qa.ps1`, nunca contra la base real.

**Protección:** `QA_BASE_URL` y `QA_FRONTEND_URL` deben estar en `QA_URLS_PERMITIDAS`. Si no
están, o si la lista está vacía, la ejecución se rechaza con 409 y el ejecutor tampoco corre
ningún caso (segunda barrera). La pantalla muestra a qué URL va a apuntar y pide confirmación
antes de cada ejecución. El TQA no puede saber a qué base está conectado PhishShield: por eso
en la lista solo van las URL de la instalación de pruebas.

## Arquitectura (hexagonal, paquete `bo.phishshield.qa`)

| Vertical | Qué tiene |
|---|---|
| `pruebas` | El centro de pruebas copiado de PhishShield: dominio (`Ejecucion`, `DestinoPruebas`…), casos de uso, ejecutor JUnit, casos (`infrastructure/ejecutor/casos/{api,ui,carga}`), reportes, correo, IA y la API `/api/qa` |
| `auth` | Login propio: un administrador desde variables, BCrypt y JWT HS256 (emisor `phishshield-tqa`) |
| `shared` | `UsuarioActual`, paginación, seguridad y manejo de errores |

Igual que en PhishShield, nada dentro de `domain/` importa Spring ni JPA (`DominioLimpioTest`
lo revisa en cada `mvnw test`). La capa `application` no lleva anotaciones de Spring.

## Variables (`qa-backend/.env`, ignorado por git; ejemplo en [`.env.example`](.env.example))

| Variable | Para qué | Por defecto |
|---|---|---|
| `QA_DB_URL`, `QA_DB_USUARIO`, `QA_DB_PASSWORD` | Base `phishshield_tqa` | `jdbc:postgresql://localhost:5432/phishshield_tqa`, `phishshield`, (el script la toma del contenedor) |
| `QA_ADMIN_USUARIO`, `QA_ADMIN_HASH` | Login del TQA (hash BCrypt) | — (sin ellas nadie entra) |
| `QA_JWT_SECRET`, `QA_JWT_DURACION` | Firma y vida del JWT (≥ 32 caracteres) | (el script genera una al azar), `2h` |
| `QA_BASE_URL`, `QA_FRONTEND_URL` | PhishShield que se prueba | `http://localhost:8080`, `http://localhost:4200` |
| `QA_URLS_PERMITIDAS` | Lista separada por comas | vacía = no se ejecuta nada |
| `QA_TEST_USER`, `QA_TEST_PASSWORD` | Administrador de prueba **de PhishShield** (en `phishshield_qa`) | — (los casos que lo usan quedan NOT_RUN) |
| `QA_IA_URL` | Servicio de IA de PhishShield | `http://localhost:8000` |
| `QA_AMBIENTE`, `QA_EVIDENCIAS_DIR`, `QA_CORS_ORIGENES` | Nombre en reportes, carpeta de evidencias, origen del frontend | `phishshield_qa`, `qa-evidencias`, `http://localhost:4300` |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `MAIL_STARTTLS` | Correo (opcional) | sin envío |
| `QA_IA_PROVEEDOR` | Proveedor del asistente de IA (opcional): `claude` u `openai` (cualquier API compatible con OpenAI: Groq, Ollama, Gemini…). Otro valor lo apaga con un aviso en el log | `claude` |
| `ANTHROPIC_API_KEY`, `QA_IA_MODELO`, `QA_IA_API_URL` | Con `claude`: clave (la activa), modelo y URL | sin asistente, `claude-opus-5-5`, `https://api.anthropic.com` |
| `QA_IA_API_URL`, `QA_IA_MODELO`, `QA_IA_CLAVE` | Con `openai`: URL base (se le agrega `/chat/completions`) y modelo, **obligatorios**; clave opcional (Ollama local no la usa) | sin asistente (no hay valores por defecto) |

**Nunca** se muestran ni se commitean `QA_ADMIN_HASH`, `QA_JWT_SECRET`, `QA_TEST_PASSWORD`,
`MAIL_PASSWORD`, `ANTHROPIC_API_KEY` ni `QA_IA_CLAVE`.

Ejemplos del asistente con un proveedor gratuito (comentados en [`.env.example`](.env.example)):

| Proveedor | `QA_IA_API_URL` | `QA_IA_MODELO` (ejemplo) | `QA_IA_CLAVE` |
|---|---|---|---|
| Groq | `https://api.groq.com/openai/v1` | `llama-3.3-70b-versatile` | sí |
| Ollama (local) | `http://localhost:11434/v1` | `llama3.2` | no |
| Gemini | `https://generativelanguage.googleapis.com/v1beta/openai` | `gemini-2.5-flash` | sí |

Con cualquier proveedor el asistente solo explica: nunca cambia PASS ni FAIL. Si la API falla,
tarda más de 120 s o responde algo que no es el JSON pedido, se avisa en el log y la pantalla
dice que no respondió.

## Primera vez

```powershell
cd qa-backend
copy .env.example .env
# Administrador del TQA: contraseña al azar; hash y contraseña inicial quedan en .env
powershell -ExecutionPolicy Bypass -File herramientas\crear-admin-tqa.ps1
# Administrador de prueba de PhishShield en phishshield_qa (+ QA_TEST_* en .env)
powershell -ExecutionPolicy Bypass -File herramientas\crear-usuario-qa.ps1
# Chromium para Playwright (una sola vez; queda en %LOCALAPPDATA%\ms-playwright)
.\mvnw.cmd -q dependency:build-classpath "-Dmdep.outputFile=target\cp.txt"
java -cp (Get-Content target\cp.txt) com.microsoft.playwright.CLI install chromium
```

La contraseña inicial del administrador del TQA está en `QA_ADMIN_CONTRASENA_INICIAL`
(`.env`): `qa-backend` no la lee. Cópiela para entrar la primera vez y después borre esa
línea. Para elegir su propia contraseña use `herramientas\GenerarHashBcrypt.java` (ver su
comentario) y pegue el hash en `QA_ADMIN_HASH`.

## Levantar

```powershell
# Antes: PhishShield contra phishshield_qa (backend\herramientas\levantar-backend-qa.ps1),
# su frontend en 4200 y, para integración y robustez, el servicio de IA en 8000.
powershell -ExecutionPolicy Bypass -File C:\proyectos\phishshield-bolivia\qa-backend\herramientas\levantar-qa-backend.ps1
# -SinCorreo: vacía MAIL_* solo en esa sesión (reportes sin envío)
```

El script lee `.env`, completa `QA_DB_PASSWORD` y `QA_JWT_SECRET` si faltan y muestra el
destino y la lista permitida, sin mostrar ningún secreto.

## API (todo exige `Authorization: Bearer <jwt>`, salvo el login)

| Método y ruta | Qué hace |
|---|---|
| `POST /api/auth/login` | `{usuario, contrasena}` → `{tokenAcceso, venceEn, usuario}`; 401 si no coinciden |
| `GET /api/auth/yo` | Comprueba la sesión |
| `GET /api/qa/destino` | A qué PhishShield se va a apuntar y si está permitido |
| `GET /api/qa/casos` | Catálogo |
| `POST /api/qa/ejecuciones` | Lanza una suite o casos sueltos (202; 409 si hay otra activa o el destino no está permitido) |
| `GET /api/qa/ejecuciones`, `GET /api/qa/ejecuciones/{id}` | Historial paginado y detalle |
| `POST /api/qa/ejecuciones/{id}/detener` | Detiene una ejecución |
| `GET /api/qa/ejecuciones/{id}/reporte.pdf` · `.html` · `/evidencias?ruta=` | Reportes y capturas |
| `GET /api/qa/capacidades`, `POST …/analisis-ia`, `POST …/resumen-ia` | Correo y asistente opcionales |

Ejemplos en [`qa.http`](qa.http).

## Pruebas

```powershell
.\mvnw.cmd test                       # 141 pruebas; contextLoads necesita phishshield_tqa y QA_DB_PASSWORD
.\mvnw.cmd test "-Dtest=*Test"        # sin contextLoads (lo que corre la CI)
```

Cobertura en `target/site/jacoco/index.html` (al 06/12/2026: 70,7 % de líneas y 60,0 % de
ramas; los casos de `ejecutor/casos` se excluyen porque se ejecutan contra PhishShield
levantado, no con Maven).

## Si se cambia el catálogo

Cambiar `database/initdb/02_semilla.sql` (ASCII, textos con tildes como `U&'...'`) y la base
`phishshield_tqa` con el mismo `UPDATE`/`INSERT`. Al agregar una clase de casos, sumarla a
`RegistroCasosQA.CLASES`. `RegistroCasosQATest` revisa que cada `@CasoQA` exista en la semilla.

## Documentación del trabajo de Testing

En [`docs/`](docs/): plan de pruebas, matriz de trazabilidad, registro de defectos, informe
de ejecución y las bitácoras `PROGRESO_QA.md` (detallada) y `PROGRESO_TQA.md` (vista de
conjunto).
