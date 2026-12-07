# PhishShield TQA — qa-frontend

Pantalla del **centro de pruebas** de PhishShield, como aplicación aparte. Angular 22 y
TypeScript 6 (las mismas versiones que `frontend/`), puerto **4300**. Habla solo con
[`qa-backend`](../qa-backend/README.md) (puerto 8090); nunca llama a PhishShield directamente.

## Qué tiene

- **Login** (`/login`) con el administrador del TQA (`QA_ADMIN_USUARIO` de `qa-backend/.env`).
  No es una cuenta de PhishShield.
- **Centro de Pruebas** (`/`): catálogo de 28 casos por tipo y suite, ejecución de suites o
  casos sueltos, avance en vivo, detalle de cada caso con pasos, evidencia de API y capturas,
  historial y descarga de los reportes PDF y HTML.
- **Destino visible:** arriba se ve a qué API e interfaz de PhishShield apuntan las pruebas.
  Antes de cada ejecución se vuelve a consultar y se pide confirmación. Si no está en
  `QA_URLS_PERMITIDAS`, no se lanza nada.
- `authGuard` (todo menos el login exige sesión), `invitadoGuard` (quien ya entró no ve el
  login) y un interceptor que agrega el JWT a cada petición a qa-backend. No hay token de
  refresco: con un 401, el interceptor borra la sesión y vuelve al login. La sesión se guarda
  en `localStorage` con el prefijo `tqa.`.
- Marca **"PhishShield TQA"** en verde azulado. Los estilos globales salen de
  `frontend/src/styles.css`, sin las secciones que solo usan otras pantallas de PhishShield.

## Configuración

La URL del API sale **solo** de [`src/environments/environment.ts`](src/environments/environment.ts):

```ts
export const environment = { apiUrl: 'http://localhost:8090/api' };
```

Si qa-backend corre en otro puerto, cambie ese archivo y `QA_CORS_ORIGENES` en qa-backend.

## Comandos

```powershell
cd qa-frontend
npm install                     # la primera vez
$env:PORT = "4300"; npm start   # http://localhost:4300 (en las sesiones de Claude existe PORT=0)
npm test -- --watch=false       # 50 pruebas con Vitest
npm run build                   # build de producción (sin advertencias)
```

Antes de entrar tienen que estar arriba qa-backend y, para ejecutar casos, PhishShield
contra `phishshield_qa` (ver el README principal, "Dos sistemas").
