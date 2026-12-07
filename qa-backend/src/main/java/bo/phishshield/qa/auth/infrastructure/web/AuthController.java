package bo.phishshield.qa.auth.infrastructure.web;

import bo.phishshield.qa.auth.application.ComandoIniciarSesion;
import bo.phishshield.qa.auth.application.IniciarSesionUseCase;
import bo.phishshield.qa.auth.domain.model.CredencialesInvalidasException;
import bo.phishshield.qa.auth.domain.model.TokenAcceso;
import bo.phishshield.qa.auth.infrastructure.web.dto.LoginRequest;
import bo.phishshield.qa.auth.infrastructure.web.dto.LoginResponse;
import bo.phishshield.qa.shared.domain.model.UsuarioActual;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Login del TQA. POST /api/auth/login es publico; GET /api/auth/yo exige token
 * y sirve para que la pantalla compruebe que la sesion sigue viva.
 * Los intentos quedan en el log (no hay tabla de auditoria).
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final IniciarSesionUseCase iniciarSesion;

    public AuthController(IniciarSesionUseCase iniciarSesion) {
        this.iniciarSesion = iniciarSesion;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest peticion) {
        String usuario = peticion.usuario().strip();
        try {
            TokenAcceso token = iniciarSesion.ejecutar(new ComandoIniciarSesion(usuario, peticion.contrasena()));
            log.info("TQA: inicio de sesion de {}", usuario);
            return new LoginResponse(token.valor(), token.venceEn(), usuario);
        } catch (CredencialesInvalidasException ex) {
            log.warn("TQA: inicio de sesion fallido para {}", usuario);
            throw ex;
        }
    }

    @GetMapping("/yo")
    public Map<String, String> yo(@AuthenticationPrincipal UsuarioActual quien) {
        return Map.of("usuario", quien.usuario());
    }
}
