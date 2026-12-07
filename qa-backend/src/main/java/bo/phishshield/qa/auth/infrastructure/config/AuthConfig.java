package bo.phishshield.qa.auth.infrastructure.config;

import bo.phishshield.qa.auth.application.IniciarSesionUseCase;
import bo.phishshield.qa.auth.domain.port.out.AdministradorPort;
import bo.phishshield.qa.auth.domain.port.out.TokenAccesoPort;
import bo.phishshield.qa.auth.domain.port.out.VerificadorContrasenaPort;
import bo.phishshield.qa.auth.infrastructure.security.BCryptVerificadorAdapter;
import bo.phishshield.qa.auth.infrastructure.security.JwtTokenAccesoAdapter;
import bo.phishshield.qa.shared.infrastructure.security.JwtPropiedades;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtEncoder;

/**
 * Cablea la vertical auth sin anotar la capa application.
 * Cada @Bean equivale a builder.Services.AddSingleton(...) en .NET.
 */
@Configuration
@EnableConfigurationProperties(AdminPropiedades.class)
public class AuthConfig {

    private static final Logger log = LoggerFactory.getLogger(AuthConfig.class);

    @Bean
    public AdministradorPort administradorPort(AdminPropiedades propiedades) {
        if (!propiedades.configurado()) {
            log.warn("QA_ADMIN_USUARIO o QA_ADMIN_HASH no estan definidas: nadie podra iniciar sesion en el TQA");
        }
        return new AdministradorVariablesAdapter(propiedades);
    }

    @Bean
    public VerificadorContrasenaPort verificadorContrasena() {
        return new BCryptVerificadorAdapter();
    }

    @Bean
    public TokenAccesoPort tokenAccesoPort(JwtEncoder encoder, JwtPropiedades propiedades) {
        return new JwtTokenAccesoAdapter(encoder, propiedades);
    }

    @Bean
    public IniciarSesionUseCase iniciarSesionUseCase(AdministradorPort administradores,
                                                     VerificadorContrasenaPort verificador,
                                                     TokenAccesoPort tokens) {
        return new IniciarSesionUseCase(administradores, verificador, tokens);
    }
}
