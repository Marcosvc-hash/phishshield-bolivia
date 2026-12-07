import { environment } from '../../environments/environment';

/**
 * Direccion base del backend. Todas las peticiones a esta URL llevan el token.
 * Sale de src/environments/environment.ts: ningun otro archivo la escribe a mano.
 */
export const API_URL = environment.apiUrl;
