package bo.phishshield.qa.auth.infrastructure.config;

import bo.phishshield.qa.auth.domain.model.Administrador;
import bo.phishshield.qa.auth.domain.port.out.AdministradorPort;

import java.util.Locale;
import java.util.Optional;

/**
 * El administrador sale de las variables de entorno, no de una tabla.
 * El usuario se compara sin distinguir mayusculas (como un correo).
 */
public class AdministradorVariablesAdapter implements AdministradorPort {

    private final AdminPropiedades propiedades;

    public AdministradorVariablesAdapter(AdminPropiedades propiedades) {
        this.propiedades = propiedades;
    }

    @Override
    public Optional<Administrador> buscarPorUsuario(String usuario) {
        if (!propiedades.configurado() || usuario == null) {
            return Optional.empty();
        }
        String configurado = propiedades.usuario().strip();
        if (!configurado.toLowerCase(Locale.ROOT).equals(usuario.strip().toLowerCase(Locale.ROOT))) {
            return Optional.empty();
        }
        return Optional.of(new Administrador(configurado, propiedades.hash().strip()));
    }
}
