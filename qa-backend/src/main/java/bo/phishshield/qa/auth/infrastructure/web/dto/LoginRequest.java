package bo.phishshield.qa.auth.infrastructure.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Escriba el usuario") @Size(max = 150) String usuario,
        @NotBlank(message = "Escriba la contraseña") @Size(max = 200) String contrasena) {

    @Override
    public String toString() {
        return "LoginRequest[usuario=" + usuario + ", contrasena=***]";
    }
}
