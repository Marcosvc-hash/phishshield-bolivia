package bo.phishshield.qa.auth.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Administrador del TQA (bloque tqa.admin): QA_ADMIN_USUARIO y QA_ADMIN_HASH.
 * El hash BCrypt se genera con qa-backend/herramientas/GenerarHashBcrypt.java
 * y va en qa-backend/.env (ignorado por git), nunca en el repositorio.
 */
@ConfigurationProperties("tqa.admin")
public record AdminPropiedades(String usuario, String hash) {

    public boolean configurado() {
        return usuario != null && !usuario.isBlank() && hash != null && !hash.isBlank();
    }

    @Override
    public String toString() {
        return "AdminPropiedades[usuario=" + usuario + ", hash=" + (configurado() ? "***" : "(vacio)") + "]";
    }
}
