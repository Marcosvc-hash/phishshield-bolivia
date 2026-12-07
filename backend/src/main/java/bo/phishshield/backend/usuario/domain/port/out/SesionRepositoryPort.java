package bo.phishshield.backend.usuario.domain.port.out;

import bo.phishshield.backend.usuario.domain.model.SesionRefresco;

import java.util.Optional;

/** Persistencia de las sesiones (tokens de refresco) en la tabla sesiones. */
public interface SesionRepositoryPort {

    SesionRefresco guardar(SesionRefresco sesion);

    Optional<SesionRefresco> buscarPorHash(String hashToken);

    /**
     * Revoca la sesion solo si todavia no estaba revocada, en una sola
     * sentencia (UPDATE ... WHERE id = ? AND NOT revocada). Devuelve true si
     * esta llamada fue la que la revoco. Con dos peticiones a la vez con el
     * mismo token, solo una recibe true: la otra sabe que perdio (S5).
     */
    boolean revocarSiVigente(Long idSesion);

    /** Revoca todas las sesiones abiertas del usuario. Devuelve cuantas revoco. */
    int revocarTodasDe(Long idUsuario);
}
