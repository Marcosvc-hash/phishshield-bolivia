package bo.phishshield.qa.auth.domain.port.out;

import bo.phishshield.qa.auth.domain.model.Administrador;

import java.util.Optional;

/** De donde sale el administrador del TQA (en la implementacion actual, de variables de entorno). */
public interface AdministradorPort {

    /** Vacio si el usuario no es el administrador o si el administrador no esta configurado. */
    Optional<Administrador> buscarPorUsuario(String usuario);
}
