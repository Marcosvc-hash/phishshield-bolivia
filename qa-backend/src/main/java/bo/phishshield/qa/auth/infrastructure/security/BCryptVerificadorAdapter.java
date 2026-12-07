package bo.phishshield.qa.auth.infrastructure.security;

import bo.phishshield.qa.auth.domain.port.out.VerificadorContrasenaPort;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** BCrypt con costo 10, el mismo de PhishShield y de herramientas/GenerarHashBcrypt.java. */
public class BCryptVerificadorAdapter implements VerificadorContrasenaPort {

    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(10);

    @Override
    public boolean coincide(String contrasenaPlana, String hash) {
        return bcrypt.matches(contrasenaPlana, hash);
    }
}
