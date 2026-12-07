package bo.phishshield.qa.auth.domain.port.out;

/** Compara una contrasena en claro con su hash (BCrypt en la implementacion). */
public interface VerificadorContrasenaPort {

    boolean coincide(String contrasenaPlana, String hash);
}
