package bo.phishshield.qa.auth.infrastructure.web;

import bo.phishshield.qa.auth.domain.model.CredencialesInvalidasException;
import bo.phishshield.qa.shared.infrastructure.web.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 401 con el formato JSON comun cuando el usuario o la contrasena no coinciden. */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AuthExceptionHandler {

    @ExceptionHandler(CredencialesInvalidasException.class)
    public ResponseEntity<ErrorResponse> credencialesInvalidas(CredencialesInvalidasException ex,
                                                               HttpServletRequest peticion) {
        HttpStatus estado = HttpStatus.UNAUTHORIZED;
        return ResponseEntity.status(estado).body(
                ErrorResponse.simple(estado.value(), estado.getReasonPhrase(), ex.getMessage(),
                        peticion.getRequestURI()));
    }
}
