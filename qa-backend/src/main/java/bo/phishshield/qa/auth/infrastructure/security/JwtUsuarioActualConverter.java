package bo.phishshield.qa.auth.infrastructure.security;

import bo.phishshield.qa.auth.domain.model.Administrador;
import bo.phishshield.qa.auth.domain.port.out.AdministradorPort;
import bo.phishshield.qa.shared.domain.model.UsuarioActual;
import bo.phishshield.qa.shared.infrastructure.security.UsuarioActualToken;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Se ejecuta en cada peticion con token, despues de que Spring valido la
 * firma, el emisor y el vencimiento. Igual que en PhishShield, no confia solo
 * en el token: comprueba que su usuario siga siendo el administrador
 * configurado. Si se cambia QA_ADMIN_USUARIO, los tokens viejos dejan de servir.
 */
@Component
public class JwtUsuarioActualConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final AdministradorPort administradores;

    public JwtUsuarioActualConverter(AdministradorPort administradores) {
        this.administradores = administradores;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Administrador admin = administradores.buscarPorUsuario(jwt.getSubject())
                .orElseThrow(() -> new DisabledException("La cuenta del token ya no es la del administrador"));
        return new UsuarioActualToken(new UsuarioActual(admin.usuario()), jwt.getTokenValue());
    }
}
