/**
 * Configuracion del frontend. La URL del API sale SOLO de aqui
 * (≈ appsettings.json en .NET): para apuntar a otro backend se cambia este
 * archivo y nada mas. El backend escucha en el puerto 8080 y su CORS solo
 * admite http://localhost:4200.
 */
export const environment = {
  apiUrl: 'http://localhost:8080/api',
};
