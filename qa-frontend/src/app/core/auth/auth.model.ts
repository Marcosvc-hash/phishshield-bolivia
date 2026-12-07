/** Respuesta de POST /api/auth/login de qa-backend. */
export interface LoginResponse {
  tokenAcceso: string;
  venceEn: string;
  usuario: string;
}

/** Lo que se guarda de la sesion en el navegador. */
export interface SesionTqa {
  tokenAcceso: string;
  venceEn: string;
  usuario: string;
}
