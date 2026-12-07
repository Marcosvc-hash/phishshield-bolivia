package bo.phishshield.backend.usuario.domain.model;

import bo.phishshield.backend.shared.domain.model.Rol;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;

public class Usuario {

    /** chk_usuarios_intentos: la columna no admite mas de 100. */
    private static final int MAXIMO_INTENTOS_REGISTRADOS = 100;

    /** Intentos fallidos seguidos que bloquean la cuenta (S3). */
    public static final int INTENTOS_PARA_BLOQUEAR = 5;
    /** Cuanto dura el bloqueo temporal. Pasado ese tiempo se puede volver a intentar. */
    public static final Duration DURACION_BLOQUEO = Duration.ofMinutes(15);

    /** Hasta cuando esta bloqueada la cuenta por intentos fallidos, o null. Columna bloqueado_hasta (V22). */
    private OffsetDateTime bloqueadoHasta;

    private final Long id;
    private final UUID uuidPublico;
    private final Long idEmpresa;
    private final String nombres;
    private final String apellidos;
    private final String email;
    private final String passwordHash;
    private Rol rol;
    private EstadoUsuario estado;
    private final boolean emailVerificado;
    private int intentosFallidos;
    private OffsetDateTime ultimoLogin;
    private final OffsetDateTime creadoEn;

    public Usuario(Long id, UUID uuidPublico, Long idEmpresa,
                   String nombres, String apellidos, String email, String passwordHash,
                   Rol rol, EstadoUsuario estado, boolean emailVerificado,
                   int intentosFallidos, OffsetDateTime ultimoLogin, OffsetDateTime creadoEn) {

        if (nombres == null || nombres.isBlank()) {
            throw new IllegalArgumentException("Los nombres del usuario son obligatorios");
        }
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("El email es obligatorio");
        }
        if (!email.equals(email.toLowerCase())) {
            throw new IllegalArgumentException("El email debe estar en minúsculas: " + email);
        }
        if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new IllegalArgumentException("Formato de email inválido: " + email);
        }
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("El usuario necesita una contraseña");
        }
        if (rol == null) {
            throw new IllegalArgumentException("El rol es obligatorio");
        }
        if (estado == null) {
            throw new IllegalArgumentException("El estado es obligatorio");
        }

        this.id = id;
        this.uuidPublico = uuidPublico;
        this.idEmpresa = idEmpresa;
        this.nombres = nombres;
        this.apellidos = apellidos;
        this.email = email;
        this.passwordHash = passwordHash;
        this.rol = rol;
        this.estado = estado;
        this.emailVerificado = emailVerificado;
        this.intentosFallidos = intentosFallidos;
        this.ultimoLogin = ultimoLogin;
        this.creadoEn = creadoEn;
    }

    /** Igual que el constructor de arriba, con el bloqueo temporal leido de la base. */
    public Usuario(Long id, UUID uuidPublico, Long idEmpresa,
                   String nombres, String apellidos, String email, String passwordHash,
                   Rol rol, EstadoUsuario estado, boolean emailVerificado,
                   int intentosFallidos, OffsetDateTime ultimoLogin, OffsetDateTime creadoEn,
                   OffsetDateTime bloqueadoHasta) {
        this(id, uuidPublico, idEmpresa, nombres, apellidos, email, passwordHash, rol, estado,
                emailVerificado, intentosFallidos, ultimoLogin, creadoEn);
        this.bloqueadoHasta = bloqueadoHasta;
    }

    /**
     * Usuario que se registra solo: siempre USUARIO, sin empresa y activo.
     * El email queda sin verificar porque todavia no se envian correos.
     */
    public static Usuario registrado(String nombres, String apellidos,
                                     String email, String passwordHash) {
        return new Usuario(null, null, null, nombres, apellidos, email, passwordHash,
                Rol.USUARIO, EstadoUsuario.ACTIVO, false, 0, null, null);
    }

    /**
     * Usuario que crea un administrador desde el panel, ya con su rol y su
     * empresa. Quien puede crear que rol lo decide PoliticaGestionUsuarios
     * antes de llegar aca.
     */
    public static Usuario creadoPorAdmin(String nombres, String apellidos, String email,
                                         String passwordHash, Rol rol, Long idEmpresa) {
        return new Usuario(null, null, idEmpresa, nombres, apellidos, email, passwordHash,
                rol, EstadoUsuario.ACTIVO, false, 0, null, null);
    }

    /**
     * El cambio rige desde la siguiente peticion de esa persona:
     * JwtUsuarioActualConverter relee el rol de la base cada vez.
     */
    public void cambiarRol(Rol nuevo) {
        if (nuevo == null) {
            throw new IllegalArgumentException("El rol es obligatorio");
        }
        this.rol = nuevo;
    }

    /**
     * Solo se exige que la cuenta este activa. email_verificado queda como
     * dato informativo hasta que exista el envio de correos de verificacion.
     */
    public boolean puedeIniciarSesion() {
        return estado == EstadoUsuario.ACTIVO;
    }

    public void registrarLoginExitoso(OffsetDateTime momento) {
        this.intentosFallidos = 0;
        this.bloqueadoHasta = null;
        this.ultimoLogin = momento;
    }

    /**
     * Cuenta un intento fallido. Al llegar a INTENTOS_PARA_BLOQUEAR seguidos,
     * la cuenta queda bloqueada DURACION_BLOQUEO y el contador vuelve a 0:
     * cuando vence el bloqueo hay otros 5 intentos.
     */
    public void registrarLoginFallido(OffsetDateTime momento) {
        if (intentosFallidos < MAXIMO_INTENTOS_REGISTRADOS) {
            intentosFallidos++;
        }
        if (intentosFallidos >= INTENTOS_PARA_BLOQUEAR) {
            bloqueadoHasta = momento.plus(DURACION_BLOQUEO);
            intentosFallidos = 0;
        }
    }

    /** true mientras dure el bloqueo temporal por intentos fallidos. */
    public boolean estaBloqueado(OffsetDateTime ahora) {
        return bloqueadoHasta != null && bloqueadoHasta.isAfter(ahora);
    }

    /** Reactivar desde el panel tambien levanta el bloqueo temporal. */
    public void activar() {
        this.estado = EstadoUsuario.ACTIVO;
        this.intentosFallidos = 0;
        this.bloqueadoHasta = null;
    }

    public void desactivar() {
        this.estado = EstadoUsuario.INACTIVO;
    }

    public String nombreCompleto() {
        return apellidos == null || apellidos.isBlank()
                ? nombres
                : nombres + " " + apellidos;
    }

    public Long getId() { return id; }
    public UUID getUuidPublico() { return uuidPublico; }
    public Long getIdEmpresa() { return idEmpresa; }
    public String getNombres() { return nombres; }
    public String getApellidos() { return apellidos; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Rol getRol() { return rol; }
    public EstadoUsuario getEstado() { return estado; }
    public boolean isEmailVerificado() { return emailVerificado; }
    public int getIntentosFallidos() { return intentosFallidos; }
    public OffsetDateTime getUltimoLogin() { return ultimoLogin; }
    public OffsetDateTime getCreadoEn() { return creadoEn; }
    public OffsetDateTime getBloqueadoHasta() { return bloqueadoHasta; }
}
