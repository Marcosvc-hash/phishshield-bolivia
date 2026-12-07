package bo.phishshield.qa.auth.domain.port.out;

import bo.phishshield.qa.auth.domain.model.TokenAcceso;

/** Emite el JWT de acceso para un usuario ya autenticado. */
public interface TokenAccesoPort {

    TokenAcceso emitir(String usuario);
}
