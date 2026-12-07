package bo.phishshield.qa.shared.domain.model;

/**
 * Quien hace la peticion. Lo arma la capa de seguridad a partir del JWT y lo
 * reciben los casos de uso, que asi no saben nada de JWT ni de Spring.
 *
 * El TQA tiene un solo administrador (QA_ADMIN_USUARIO), asi que ya no hay
 * roles ni empresas: el AlcanceDatos de PhishShield dejo de tener sentido.
 */
public record UsuarioActual(String usuario) {

    public UsuarioActual {
        if (usuario == null || usuario.isBlank()) {
            throw new IllegalArgumentException("El usuario actual necesita un nombre");
        }
    }

    /**
     * Destinatario por defecto de los reportes: el usuario, si es un correo.
     * Si no lo es, devuelve null y hay que escribir el correo en la pantalla.
     */
    public String correo() {
        return usuario.contains("@") ? usuario : null;
    }
}
