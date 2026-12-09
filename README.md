# PhishShield Bolivia

Plataforma de detección y prevención contra el phishing y el fraude
digital, basada en inteligencia artificial y adaptada al contexto boliviano.

Proyecto universitario — La Paz, Bolivia, 2026.

---

## Estado del proyecto

| Hito | Contenido | Estado |
|---|---|---|
| Hito 1 | Documento de avance: problema, objetivos, alcance | Completado |
| Hito 2 | Arquitectura definida + diseño de base de datos | Completado |
| Hito 3 | Primera presentación funcional (backend + frontend + IA base) | Completado: análisis de URL por reglas y modelo de IA, autenticación con JWT, panel de administración y reportes por empresa |
| Hito 4 | Sistema integrado listo para demo | En curso (diciembre de 2026): centro de pruebas separado como PhishShield TQA, 4 reglas de URL nuevas medidas antes y después, bloqueo de cuentas y límite de peticiones |

---

## Estructura del repositorio

```
phishshield-bolivia/
├── .github/workflows/ci.yml   Integración continua: PhishShield (backend, frontend, IA) y PhishShield TQA
├── database/        PostgreSQL 18 en Docker
│   ├── initdb/        Esquema, datos de ejemplo y vistas del panel (01 a 03)
│   └── migraciones/   Cambios para bases ya creadas (V2__... a V18__...; V18 preparada, sin aplicar)
├── backend/         API REST Spring Boot, arquitectura hexagonal por verticales
│   ├── src/main/java/bo/phishshield/backend/
│   │   ├── analisis/    Motor de reglas para URL e integración con el modelo de IA
│   │   ├── usuario/     Registro, login con JWT y gestión de usuarios
│   │   ├── empresa/     Empresas cliente
│   │   ├── panel/       Datos del panel de administración
│   │   ├── historial/   Historial de análisis con filtros
│   │   ├── alerta/      Bandeja de alertas
│   │   ├── listas/      Listas blanca, negra y gris de dominios
│   │   ├── auditoria/   Registro de accesos y acciones administrativas
│   │   ├── reporte/     Reportes por empresa y período (HU-17), con descarga en PDF
│   │   └── shared/      Seguridad, paginación y manejo global de errores
│   ├── herramientas/  Scripts: levantar el backend contra la base de pruebas, hash BCrypt
│   └── *.http         Peticiones de ejemplo (analisis, auth, empresas, reportes)
├── frontend/        Aplicación Angular: analizador y panel de administración
├── ia/              Modelo de detección de URL en Python (scikit-learn) y servicio de predicción (FastAPI)
├── qa-backend/      PhishShield TQA: API del centro de pruebas (Spring Boot, puerto 8090), base phishshield_tqa
│   └── docs/          Plan de pruebas, matriz, defectos, informe y bitácoras del trabajo de Testing
├── qa-frontend/     PhishShield TQA: pantalla del centro de pruebas (Angular, puerto 4300)
└── docs/            Guías e informe del modelo de IA
```

---

## Stack tecnológico

| Capa | Tecnología |
|---|---|
| Backend | Java 25, Spring Boot 4.1 (Web MVC, Data JPA, Validation), Maven Wrapper |
| Base de datos | PostgreSQL 18 (Docker), pgAdmin 4 |
| Frontend | Angular 22, TypeScript 6, pruebas con Vitest |
| Seguridad | Spring Security + JWT (HS256), contraseñas con BCrypt |
| IA | Python 3.11+ con scikit-learn; servicio de predicción con FastAPI |
| Pruebas automatizadas | JUnit 6, Vitest y pytest en cada sistema; en PhishShield TQA además JUnit Platform Launcher, Rest Assured, Playwright (Chromium) y un generador de carga propio |
| Reportes y calidad | OpenPDF (reportes PDF), JaCoCo (cobertura), GitHub Actions (CI) |
| Infraestructura | Docker y Docker Compose |

---

## Cómo levantar el entorno

Requisitos: Docker Desktop en ejecución, JDK 25, Node.js con npm y Python 3.11 o
superior (para el servicio de IA).

### 1. Base de datos

```powershell
cd database
copy .env.example .env      # la primera vez; edite .env con sus contraseñas
docker compose up -d
```

Levanta PostgreSQL 18 en el puerto 5432 y pgAdmin en el 5050, con el esquema y
los datos de ejemplo. El detalle está en [`database/README.md`](database/README.md).

### 2. Aplicar migraciones (solo si su base ya existía)

Las bases creadas antes de un cambio de esquema o de datos necesitan las
migraciones de `database/migraciones/`. Desde la raíz del repositorio, en
PowerShell (que no admite `<`):

```powershell
Get-Content database\migraciones\V2__regla_lista_negra.sql | docker exec -i phishshield-db psql -U phishshield -d phishshield
Get-Content database\migraciones\V3__ajustar_peso_typosquatting.sql | docker exec -i phishshield-db psql -U phishshield -d phishshield
Get-Content database\migraciones\V4__ajuste_reglas_y_lista_blanca.sql | docker exec -i phishshield-db psql -U phishshield -d phishshield
```

Se aplican en orden y son idempotentes: ejecutarlas dos veces no hace daño. La
lista completa y el comando de cada una están en [`database/README.md`](database/README.md).
V18 (tablas `qa_*`) y V21 (módulo educativo) borran tablas: antes de aplicarlas, respaldo con
`pg_dump`. Después de todas, cualquier base queda con las mismas 13 tablas.

### 3. Servicio de IA (puerto 8000)

El backend consulta a este servicio en cada análisis de URL. Si está apagado, el
análisis sigue funcionando solo con las reglas y el backend deja un `WARN` en su
consola.

El modelo entrenado (`ia/modelos/1.0.0/modelo.joblib`) y el dataset no están en el
repositorio: se generan la primera vez con `descargar_datos.py` y `entrenar.py`.

```powershell
cd ia
python -m venv .venv                                            # la primera vez
.\.venv\Scripts\python.exe -m pip install -r requirements.txt   # la primera vez
.\.venv\Scripts\python.exe descargar_datos.py                   # la primera vez: descarga el dataset
.\.venv\Scripts\python.exe entrenar.py                          # la primera vez: genera el modelo (varios minutos)
.\.venv\Scripts\python.exe -m uvicorn servicio:app --port 8000
```

Para comprobar que responde: `Invoke-RestMethod http://localhost:8000/salud` debe
devolver `estado = ok`. El detalle está en [`ia/README.md`](ia/README.md) y las
métricas del modelo en [`ia/FICHA_MODELO.md`](ia/FICHA_MODELO.md).

### 4. Backend (puerto 8080)

El backend necesita dos variables de entorno y no arranca si falta alguna:

- `DB_PASSWORD`: la contraseña de la base (el valor de `POSTGRES_PASSWORD` en
  `database/.env`). Nunca la escriba en `application.yaml`.
- `JWT_SECRET`: la clave con la que se firman los tokens de sesión (JWT). Debe
  tener al menos 32 caracteres y tampoco se escribe en ningún archivo del
  repositorio.

**PowerShell:**

```powershell
cd backend
$env:DB_PASSWORD = "su-contraseña"
# Clave aleatoria para firmar los tokens
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); $env:JWT_SECRET = [Convert]::ToBase64String($b)
.\mvnw.cmd spring-boot:run
```

Las variables valen solo para esa ventana de PowerShell. Como la clave se genera
de nuevo en cada ventana, las sesiones abiertas antes dejan de valer y hay que
volver a iniciar sesión. Las pruebas se ejecutan con `.\mvnw.cmd test` (la prueba
`contextLoads` también necesita la base y `DB_PASSWORD`; para `JWT_SECRET` usan
una clave falsa de prueba).

**IntelliJ IDEA:** *Run → Edit Configurations… → BackendApplication →
Environment variables* → `DB_PASSWORD=su-contraseña;JWT_SECRET=una-clave-de-al-menos-32-caracteres`.
Haga lo mismo con `DB_PASSWORD` en la plantilla de JUnit si va a ejecutar las
pruebas desde el IDE.

Hay peticiones de ejemplo en `backend/analisis.http`, `backend/auth.http`,
`backend/empresas.http` y `backend/reportes.http` (se ejecutan desde IntelliJ).

### 5. Frontend (puerto 4200)

```powershell
cd frontend
npm install        # la primera vez
npm start          # http://localhost:4200
npm test           # pruebas con Vitest
npm run build      # compilación de producción
```

---

## Dos sistemas: PhishShield y PhishShield TQA

El repositorio tiene **dos sistemas independientes**:

| | PhishShield | PhishShield TQA (centro de pruebas) |
|---|---|---|
| Qué es | La plataforma anti-phishing | La herramienta que **prueba PhishShield desde afuera** |
| Carpetas | `backend/`, `frontend/`, `ia/`, `database/` | `qa-backend/`, `qa-frontend/` |
| Puertos | API 8080, web 4200, IA 8000 | API 8090, web 4300 |
| Base | `phishshield` (real) o `phishshield_qa` (de pruebas) | `phishshield_tqa` (casos, ejecuciones, evidencia) |
| Login | Usuarios de PhishShield | Un administrador propio (`QA_ADMIN_USUARIO`) |
| Asistente de IA (opcional) | — | Claude (`ANTHROPIC_API_KEY`) o una API gratuita compatible con OpenAI: `QA_IA_PROVEEDOR=openai`, `QA_IA_API_URL`, `QA_IA_MODELO` y `QA_IA_CLAVE` (Groq, Gemini; Ollama local sin clave) |

**Cómo se relacionan:** el TQA no comparte código ni base con PhishShield. Lo prueba solo por
HTTP: Rest Assured contra su API (`QA_BASE_URL`) y Playwright contra su frontend
(`QA_FRONTEND_URL`), entrando con un administrador de prueba (`QA_TEST_USER`). Las pruebas
crean datos, así que PhishShield se levanta **contra `phishshield_qa`**, y el TQA solo ejecuta
si las dos URL están en `QA_URLS_PERMITIDAS`. Antes de cada ejecución, la pantalla muestra a
qué URL va a apuntar.

**Levantar PhishShield para que lo prueben** (base y servicio de IA como en los pasos 1 y 3):

```powershell
powershell -ExecutionPolicy Bypass -File backend\herramientas\levantar-backend-qa.ps1   # API 8080 contra phishshield_qa
cd frontend; $env:PORT = "4200"; npm start                                             # web 4200
```

**Levantar PhishShield TQA** (la primera vez: `qa-backend\herramientas\crear-admin-tqa.ps1` y
`crear-usuario-qa.ps1`; ver [`qa-backend/README.md`](qa-backend/README.md)):

```powershell
powershell -ExecutionPolicy Bypass -File qa-backend\herramientas\levantar-qa-backend.ps1  # API 8090
cd qa-frontend; $env:PORT = "4300"; npm start                                           # http://localhost:4300
```

Detalle en [`qa-backend/README.md`](qa-backend/README.md) y
[`qa-frontend/README.md`](qa-frontend/README.md). La documentación del trabajo de Testing
(plan, matriz, defectos, informe y bitácoras) está en [`qa-backend/docs/`](qa-backend/docs/).

## Calidad

- **Integración continua** (`.github/workflows/ci.yml`): en cada push y pull request corren
  las pruebas del backend de PhishShield (sin `contextLoads`, que necesita PostgreSQL), las del
  frontend y su build, las del modelo de IA y, en jobs aparte, las de `qa-backend` y las de
  `qa-frontend` con su build.
- **Pruebas y cobertura** (JaCoCo, `.\mvnw.cmd test` completo, al 07/12/2026):

  | Sistema | Pruebas | Cobertura de líneas | Cobertura de ramas |
  |---|---:|---:|---:|
  | PhishShield backend | 331 | 63,3 % (2 087 / 3 298) | 68,7 % |
  | PhishShield frontend | 106 (Vitest) + build | — | — |
  | Modelo de IA | 24 (pytest) | — | — |
  | PhishShield TQA backend | 142 | 70,6 % (1 917 / 2 716) | 59,9 % |
  | PhishShield TQA frontend | 50 (Vitest) + build | — | — |

  El 06/12/2026, tras la separación, el backend tenía 254 pruebas y 59,4 % de líneas.
- **Detección del sistema completo** (reglas + IA, por la API): 26 de 26 ataques detectados y
  0 falsos positivos sobre 63 URL legítimas; antes de las reglas de V19, 20 de 26. Detalle y
  advertencias en [`ia/datos_evaluacion/medicion_sistema.md`](ia/datos_evaluacion/medicion_sistema.md).
- **Suites del TQA** (07/12/2026, contra `phishshield_qa`): Smoke 6/6, Sanity 3/3, E2E 1/1 y
  Robustez 2/2 (TC-ROB-001 con 90 URL: precisión y recall 1,00).

---

## Metodología

Scrum, cinco sprints entre el 1 de septiembre y el 23 de noviembre de 2026,
alineados con los cuatro hitos de evaluación del curso.

---

## Convenciones de trabajo

- La rama `main` siempre debe quedar en un estado que levante sin errores.
- El trabajo se hace en ramas por funcionalidad: `feature/nombre-corto`.
- Los mensajes de commit se escriben en español y en imperativo, describiendo
  qué cambia: `Agregar validación de URL en el adaptador REST`.
- Ningún archivo con contraseñas o claves se sube al repositorio. Las
  credenciales locales van en `.env`, que está ignorado por Git.

---

## Equipo

| Integrante | Rol |
|---|---|
| Marcos Javier Vargas Callizaya | Desarrollo completo (backend, frontend, base de datos e IA) |

Docente: Ing. Gabriel Alejandro Choque Callizaya
