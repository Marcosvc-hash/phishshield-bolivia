package bo.phishshield.qa.pruebas.infrastructure.config;

import bo.phishshield.qa.pruebas.application.AsistenteQaUseCase;
import bo.phishshield.qa.pruebas.application.CorrerEjecucionUseCase;
import bo.phishshield.qa.pruebas.domain.port.out.AsistenteIAPort;
import bo.phishshield.qa.pruebas.domain.port.out.NotificadorCorreoPort;
import bo.phishshield.qa.pruebas.infrastructure.correo.NotificadorCorreoSmtpAdapter;
import bo.phishshield.qa.pruebas.infrastructure.ia.AsistenteApagadoAdapter;
import bo.phishshield.qa.pruebas.infrastructure.ia.AsistenteClaudeAdapter;
import bo.phishshield.qa.pruebas.infrastructure.ia.AsistenteOpenAiCompatibleAdapter;
import bo.phishshield.qa.pruebas.application.DetenerEjecucionUseCase;
import bo.phishshield.qa.pruebas.application.IniciarEjecucionUseCase;
import bo.phishshield.qa.pruebas.application.ListarCatalogoUseCase;
import bo.phishshield.qa.pruebas.application.ListarEjecucionesUseCase;
import bo.phishshield.qa.pruebas.application.MarcarInterrumpidasAlArrancarUseCase;
import bo.phishshield.qa.pruebas.application.ObtenerDestinoUseCase;
import bo.phishshield.qa.pruebas.application.ObtenerDetalleEjecucionUseCase;
import bo.phishshield.qa.pruebas.application.ObtenerEvidenciaUseCase;
import bo.phishshield.qa.pruebas.application.ObtenerReporteUseCase;
import bo.phishshield.qa.pruebas.application.PublicarResultadosUseCase;
import bo.phishshield.qa.pruebas.application.TrasEjecucion;
import bo.phishshield.qa.pruebas.domain.model.DestinoPruebas;
import bo.phishshield.qa.pruebas.domain.port.out.CatalogoCasosPort;
import bo.phishshield.qa.pruebas.domain.port.out.EjecucionRepositoryPort;
import bo.phishshield.qa.pruebas.domain.port.out.EjecutorPruebasPort;
import bo.phishshield.qa.pruebas.domain.port.out.EvidenciasPort;
import bo.phishshield.qa.pruebas.domain.port.out.GeneradorReportePort;
import bo.phishshield.qa.pruebas.domain.port.out.LoteRobustezPort;
import bo.phishshield.qa.pruebas.domain.port.out.PlanificadorEjecucionPort;
import bo.phishshield.qa.pruebas.infrastructure.ejecutor.JUnitEjecutorPruebasAdapter;
import bo.phishshield.qa.pruebas.infrastructure.ejecutor.RegistroCasosQA;
import bo.phishshield.qa.pruebas.infrastructure.reporte.CarpetaEvidencias;
import bo.phishshield.qa.pruebas.infrastructure.reporte.EvidenciasArchivoAdapter;
import bo.phishshield.qa.pruebas.infrastructure.reporte.GeneradorReporteAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.net.URI;
import java.time.Clock;
import java.time.ZoneId;

/**
 * Cablea la vertical pruebas sin anotar la capa application.
 *
 * @EnableAsync activa @Async (lo usa PlanificadorEjecucionAsync). Es como
 * encolar trabajo en un BackgroundService/IHostedService de .NET: la
 * peticion HTTP vuelve enseguida y las pruebas corren en otro hilo.
 */
@Configuration
@EnableAsync
@EnableConfigurationProperties({QaPropiedades.class, CorreoPropiedades.class, AsistentePropiedades.class})
public class QaConfig {

    /** Nombre del pool propio de las ejecuciones (se usa en @Async("...")). */
    public static final String POOL_EJECUCIONES = "qaPoolEjecuciones";

    private static final Logger log = LoggerFactory.getLogger(QaConfig.class);
    private static final Clock RELOJ = Clock.systemDefaultZone();
    private static final ZoneId ZONA = ZoneId.of("America/La_Paz");

    /**
     * Un solo hilo: las ejecuciones nunca corren en paralelo (una prueba de
     * carga no debe mezclarse con otra). La cola es corta porque la base ya
     * impide tener mas de una activa.
     */
    @Bean(name = POOL_EJECUCIONES)
    public ThreadPoolTaskExecutor qaPoolEjecuciones() {
        ThreadPoolTaskExecutor pool = new ThreadPoolTaskExecutor();
        pool.setCorePoolSize(1);
        pool.setMaxPoolSize(1);
        pool.setQueueCapacity(5);
        pool.setThreadNamePrefix("qa-ejecucion-");
        pool.setWaitForTasksToCompleteOnShutdown(false);
        pool.initialize();
        return pool;
    }

    @Bean
    public RegistroCasosQA registroCasosQA() {
        return new RegistroCasosQA();
    }

    /**
     * A que PhishShield apuntan las pruebas. Se arma una vez al arrancar: para
     * cambiar el destino hay que editar .env y reiniciar qa-backend.
     */
    @Bean
    public DestinoPruebas destinoPruebas(QaPropiedades propiedades) {
        return new DestinoPruebas(propiedades.baseUrl(), propiedades.frontendUrl(), propiedades.urlsPermitidas());
    }

    @Bean
    public EjecutorPruebasPort ejecutorPruebas(RegistroCasosQA registro, QaPropiedades propiedades,
                                               DestinoPruebas destino, LoteRobustezPort lote) {
        return new JUnitEjecutorPruebasAdapter(registro, propiedades, destino, RELOJ, lote);
    }

    @Bean
    public ObtenerDestinoUseCase obtenerDestinoUseCase(DestinoPruebas destino) {
        return new ObtenerDestinoUseCase(destino);
    }

    @Bean
    public CarpetaEvidencias carpetaEvidencias(QaPropiedades propiedades) {
        return CarpetaEvidencias.desde(propiedades);
    }

    @Bean
    public GeneradorReportePort generadorReporte(CarpetaEvidencias carpeta) {
        return new GeneradorReporteAdapter(carpeta, RELOJ);
    }

    @Bean
    public EvidenciasPort evidencias(CarpetaEvidencias carpeta) {
        return new EvidenciasArchivoAdapter(carpeta);
    }

    @Bean
    public NotificadorCorreoPort notificadorCorreo(CorreoPropiedades propiedades, CarpetaEvidencias carpeta) {
        return new NotificadorCorreoSmtpAdapter(propiedades, carpeta);
    }

    /**
     * Elige el adaptador del asistente de IA segun QA_IA_PROVEEDOR. Ningun caso
     * impide arrancar: si falta configuracion o el proveedor no se conoce, el
     * asistente queda apagado y la pantalla oculta sus funciones.
     */
    @Bean
    public AsistenteIAPort asistenteIA(AsistentePropiedades propiedades) {
        return switch (propiedades.proveedorEfectivo()) {
            case CLAUDE -> new AsistenteClaudeAdapter(propiedades);
            case OPENAI -> {
                if (propiedades.configuradoOpenAi()) {
                    log.info("Asistente de IA: API compatible con OpenAI en {} con el modelo {}",
                            servidor(propiedades.urlOpenAi()), propiedades.modeloOpenAi());
                } else {
                    log.warn("QA_IA_PROVEEDOR=openai pero falta {}: el asistente de IA queda apagado",
                            String.join(" y ", propiedades.faltantesOpenAi()));
                }
                yield new AsistenteOpenAiCompatibleAdapter(propiedades);
            }
            case DESCONOCIDO -> {
                log.warn("QA_IA_PROVEEDOR tiene un valor desconocido ('{}'): el asistente de IA queda apagado. "
                        + "Valores validos: claude (por defecto) u openai", recortar(propiedades.proveedor().strip()));
                yield new AsistenteApagadoAdapter();
            }
        };
    }

    /** Solo esquema y host de la URL: si alguien puso una clave en la URL, no llega al log. */
    private static String servidor(String url) {
        URI uri = URI.create(url);
        return uri.getScheme() + "://" + uri.getHost() + (uri.getPort() == -1 ? "" : ":" + uri.getPort());
    }

    private static String recortar(String texto) {
        return texto.length() <= 40 ? texto : texto.substring(0, 40) + "…";
    }

    /** Al terminar cada ejecucion: generar el PDF y el HTML y, si hay SMTP, enviarlos. */
    @Bean
    public TrasEjecucion trasEjecucion(EjecucionRepositoryPort ejecuciones, GeneradorReportePort generador,
                                       NotificadorCorreoPort notificador) {
        return new PublicarResultadosUseCase(ejecuciones, generador, notificador, RELOJ, ZONA);
    }

    @Bean
    public AsistenteQaUseCase asistenteQaUseCase(EjecucionRepositoryPort ejecuciones, AsistenteIAPort asistente,
                                                 NotificadorCorreoPort notificador) {
        return new AsistenteQaUseCase(ejecuciones, asistente, notificador);
    }

    @Bean
    public ObtenerEvidenciaUseCase obtenerEvidenciaUseCase(EvidenciasPort evidencias) {
        return new ObtenerEvidenciaUseCase(evidencias);
    }

    @Bean
    public ObtenerReporteUseCase obtenerReporteUseCase(EjecucionRepositoryPort ejecuciones,
                                                       GeneradorReportePort generador, EvidenciasPort evidencias) {
        return new ObtenerReporteUseCase(ejecuciones, generador, evidencias);
    }

    @Bean
    public IniciarEjecucionUseCase iniciarEjecucionUseCase(CatalogoCasosPort catalogo,
                                                           EjecucionRepositoryPort ejecuciones,
                                                           PlanificadorEjecucionPort planificador,
                                                           DestinoPruebas destino,
                                                           QaPropiedades propiedades) {
        String ambiente = propiedades.ambiente() == null || propiedades.ambiente().isBlank()
                ? "local" : propiedades.ambiente();
        return new IniciarEjecucionUseCase(catalogo, ejecuciones, planificador, destino, ambiente, RELOJ);
    }

    @Bean
    public CorrerEjecucionUseCase correrEjecucionUseCase(EjecucionRepositoryPort ejecuciones,
                                                         EjecutorPruebasPort ejecutor,
                                                         TrasEjecucion trasEjecucion) {
        return new CorrerEjecucionUseCase(ejecuciones, ejecutor, trasEjecucion, RELOJ);
    }

    @Bean
    public DetenerEjecucionUseCase detenerEjecucionUseCase(EjecucionRepositoryPort ejecuciones,
                                                           EjecutorPruebasPort ejecutor) {
        return new DetenerEjecucionUseCase(ejecuciones, ejecutor, RELOJ);
    }

    @Bean
    public ListarEjecucionesUseCase listarEjecucionesUseCase(EjecucionRepositoryPort ejecuciones) {
        return new ListarEjecucionesUseCase(ejecuciones);
    }

    @Bean
    public ObtenerDetalleEjecucionUseCase obtenerDetalleEjecucionUseCase(EjecucionRepositoryPort ejecuciones) {
        return new ObtenerDetalleEjecucionUseCase(ejecuciones);
    }

    @Bean
    public ListarCatalogoUseCase listarCatalogoUseCase(CatalogoCasosPort catalogo, EjecutorPruebasPort ejecutor) {
        return new ListarCatalogoUseCase(catalogo, ejecutor);
    }

    @Bean
    public MarcarInterrumpidasAlArrancarUseCase marcarInterrumpidasAlArrancarUseCase(
            EjecucionRepositoryPort ejecuciones) {
        return new MarcarInterrumpidasAlArrancarUseCase(ejecuciones, RELOJ);
    }
}
