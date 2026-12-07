package bo.phishshield.qa.auth.application;

/** Datos del formulario de login. */
public record ComandoIniciarSesion(String usuario, String contrasena) {

    /** Sin la contrasena: un record la imprimiria en el toString() por defecto. */
    @Override
    public String toString() {
        return "ComandoIniciarSesion[usuario=" + usuario + ", contrasena=***]";
    }
}
