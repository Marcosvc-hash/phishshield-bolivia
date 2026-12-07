package bo.phishshield.qa.auth.domain.model;

/**
 * El unico usuario del TQA. Sale de QA_ADMIN_USUARIO y QA_ADMIN_HASH (BCrypt):
 * no hay tabla de usuarios. La contrasena en claro nunca llega aqui.
 */
public record Administrador(String usuario, String hashContrasena) {

    public Administrador {
        if (usuario == null || usuario.isBlank() || hashContrasena == null || hashContrasena.isBlank()) {
            throw new IllegalArgumentException("El administrador necesita usuario y hash");
        }
    }

    /** Sin el hash: un record lo imprimiria en el toString() por defecto. */
    @Override
    public String toString() {
        return "Administrador[usuario=" + usuario + ", hashContrasena=***]";
    }
}
