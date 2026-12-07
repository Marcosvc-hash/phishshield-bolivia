package bo.phishshield.qa.auth.domain.model;

/**
 * Usuario o contrasena incorrectos. El mensaje es el mismo en los dos casos
 * para no revelar si el usuario existe.
 */
public class CredencialesInvalidasException extends RuntimeException {

    public CredencialesInvalidasException() {
        super("Usuario o contraseña incorrectos");
    }
}
