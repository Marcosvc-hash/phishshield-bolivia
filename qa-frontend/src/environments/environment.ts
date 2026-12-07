/**
 * Configuracion del qa-frontend. La URL del API sale SOLO de aqui: ningun
 * otro archivo la escribe a mano (≈ appsettings.json en .NET).
 * qa-backend escucha en el puerto 8090 (ver qa-backend/README.md).
 */
export const environment = {
  apiUrl: 'http://localhost:8090/api',
};
