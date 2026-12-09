package bo.phishshield.qa.pruebas.infrastructure.web;

import bo.phishshield.qa.pruebas.application.AsistenteQaUseCase;
import bo.phishshield.qa.pruebas.application.ComandoIniciarEjecucion;
import bo.phishshield.qa.pruebas.application.DetenerEjecucionUseCase;
import bo.phishshield.qa.pruebas.application.IniciarEjecucionUseCase;
import bo.phishshield.qa.pruebas.application.ListarCatalogoUseCase;
import bo.phishshield.qa.pruebas.application.ListarEjecucionesUseCase;
import bo.phishshield.qa.pruebas.application.ObtenerDestinoUseCase;
import bo.phishshield.qa.pruebas.application.ObtenerDetalleEjecucionUseCase;
import bo.phishshield.qa.pruebas.application.ObtenerEvidenciaUseCase;
import bo.phishshield.qa.pruebas.application.ObtenerReporteUseCase;
import bo.phishshield.qa.pruebas.domain.model.AnalisisFallo;
import bo.phishshield.qa.pruebas.domain.model.ArchivoEvidencia;
import bo.phishshield.qa.pruebas.domain.model.CapacidadesQa;
import bo.phishshield.qa.pruebas.domain.model.FormatoReporte;
import bo.phishshield.qa.pruebas.domain.model.Suite;
import bo.phishshield.qa.pruebas.infrastructure.web.dto.CasoResponse;
import bo.phishshield.qa.pruebas.infrastructure.web.dto.DestinoResponse;
import bo.phishshield.qa.pruebas.infrastructure.web.dto.EjecucionResponse;
import bo.phishshield.qa.pruebas.infrastructure.web.dto.FilaEjecucionResponse;
import bo.phishshield.qa.pruebas.infrastructure.web.dto.IniciarEjecucionRequest;
import bo.phishshield.qa.shared.domain.model.SolicitudPagina;
import bo.phishshield.qa.shared.domain.model.UsuarioActual;
import bo.phishshield.qa.shared.infrastructure.web.dto.PaginaResponse;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * API del Centro de Pruebas. Toda la ruta exige sesion (SeguridadConfig):
 * en el TQA hay un solo administrador, asi que no hay roles que revisar.
 * Ejemplos de uso: qa-backend/qa.http.
 */
@RestController
@RequestMapping("/api/qa")
public class QaController {

    private final ListarCatalogoUseCase listarCatalogo;
    private final IniciarEjecucionUseCase iniciarEjecucion;
    private final ListarEjecucionesUseCase listarEjecuciones;
    private final ObtenerDetalleEjecucionUseCase obtenerDetalle;
    private final DetenerEjecucionUseCase detenerEjecucion;
    private final ObtenerReporteUseCase obtenerReporte;
    private final ObtenerEvidenciaUseCase obtenerEvidencia;
    private final AsistenteQaUseCase asistente;
    private final ObtenerDestinoUseCase obtenerDestino;

    public QaController(ListarCatalogoUseCase listarCatalogo,
                        IniciarEjecucionUseCase iniciarEjecucion,
                        ListarEjecucionesUseCase listarEjecuciones,
                        ObtenerDetalleEjecucionUseCase obtenerDetalle,
                        DetenerEjecucionUseCase detenerEjecucion,
                        ObtenerReporteUseCase obtenerReporte,
                        ObtenerEvidenciaUseCase obtenerEvidencia,
                        AsistenteQaUseCase asistente,
                        ObtenerDestinoUseCase obtenerDestino) {
        this.listarCatalogo = listarCatalogo;
        this.iniciarEjecucion = iniciarEjecucion;
        this.listarEjecuciones = listarEjecuciones;
        this.obtenerDetalle = obtenerDetalle;
        this.detenerEjecucion = detenerEjecucion;
        this.obtenerReporte = obtenerReporte;
        this.obtenerEvidencia = obtenerEvidencia;
        this.asistente = asistente;
        this.obtenerDestino = obtenerDestino;
    }

    @GetMapping("/casos")
    public List<CasoResponse> casos() {
        return listarCatalogo.ejecutar().stream().map(CasoResponse::desde).toList();
    }

    /** A que PhishShield van a apuntar las pruebas y si esta en QA_URLS_PERMITIDAS. */
    @GetMapping("/destino")
    public DestinoResponse destino() {
        return DestinoResponse.desde(obtenerDestino.ejecutar());
    }

    /**
     * 202 Accepted: la ejecucion queda programada; su avance se consulta con
     * GET /ejecuciones/{id}. 409 si el destino no esta permitido.
     */
    @PostMapping("/ejecuciones")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public EjecucionResponse iniciar(@AuthenticationPrincipal UsuarioActual quien,
                                     @Valid @RequestBody IniciarEjecucionRequest peticion) {
        Suite suite = peticion.suite() == null || peticion.suite().isBlank()
                ? null : Suite.desdeValorBd(peticion.suite());
        return EjecucionResponse.desde(iniciarEjecucion.ejecutar(quien,
                new ComandoIniciarEjecucion(suite, peticion.codigos(), peticion.correo(), peticion.parametros())));
    }

    @GetMapping("/ejecuciones")
    public PaginaResponse<FilaEjecucionResponse> ejecuciones(
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "" + SolicitudPagina.TAMANO_POR_DEFECTO) int tamano) {
        return PaginaResponse.desde(listarEjecuciones.ejecutar(new SolicitudPagina(pagina, tamano)),
                FilaEjecucionResponse::desde);
    }

    @GetMapping("/ejecuciones/{id}")
    public EjecucionResponse detalle(@PathVariable UUID id) {
        return EjecucionResponse.desde(obtenerDetalle.ejecutar(id));
    }

    @PostMapping("/ejecuciones/{id}/detener")
    public EjecucionResponse detener(@PathVariable UUID id) {
        return EjecucionResponse.desde(detenerEjecucion.ejecutar(id));
    }

    /** Reporte detallado (PDF). 409 mientras la ejecucion sigue activa. */
    @GetMapping("/ejecuciones/{id}/reporte.pdf")
    public ResponseEntity<byte[]> reportePdf(@PathVariable UUID id) {
        return descarga(obtenerReporte.ejecutar(id, FormatoReporte.PDF), id, "pdf");
    }

    /** Reporte resumido (HTML autocontenido). 409 mientras la ejecucion sigue activa. */
    @GetMapping("/ejecuciones/{id}/reporte.html")
    public ResponseEntity<byte[]> reporteHtml(@PathVariable UUID id) {
        return descarga(obtenerReporte.ejecutar(id, FormatoReporte.HTML), id, "html");
    }

    /** Funciones opcionales activas: correo (MAIL_*) y asistente de IA (QA_IA_PROVEEDOR y sus variables). */
    @GetMapping("/capacidades")
    public CapacidadesQa capacidades() {
        return asistente.capacidades();
    }

    /** Causa probable de un FAIL segun el asistente de IA. 503 si no esta configurado o no responde. */
    @PostMapping("/ejecuciones/{id}/casos/{codigo}/analisis-ia")
    public Map<String, String> analizarFallo(@PathVariable UUID id, @PathVariable String codigo) {
        AnalisisFallo analisis = asistente.analizarFallo(id, codigo);
        return Map.of("causaProbable", analisis.causaProbable(),
                "evidencia", analisis.evidencia() == null ? "" : analisis.evidencia(),
                "aviso", AVISO_IA);
    }

    /** Resumen ejecutivo de una ejecucion terminada segun el asistente de IA. */
    @PostMapping("/ejecuciones/{id}/resumen-ia")
    public Map<String, String> resumir(@PathVariable UUID id) {
        return Map.of("resumen", asistente.resumir(id), "aviso", AVISO_IA);
    }

    private static final String AVISO_IA =
            "Texto generado por un asistente de IA: es una ayuda para leer el resultado; el PASS o FAIL lo decide la prueba.";

    /** Captura de un paso: GET .../evidencias?ruta={id}/capturas/TC-SMK-005-01-....png */
    @GetMapping("/ejecuciones/{id}/evidencias")
    public ResponseEntity<byte[]> evidencia(@PathVariable UUID id, @RequestParam String ruta) {
        ArchivoEvidencia archivo = obtenerEvidencia.ejecutar(id, ruta);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(archivo.tipoMime()))
                .header("X-Content-Type-Options", "nosniff")
                .body(archivo.contenido());
    }

    private static ResponseEntity<byte[]> descarga(ArchivoEvidencia archivo, UUID id, String extension) {
        String nombre = "reporte-qa-" + id.toString().substring(0, 8) + "." + extension;
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(archivo.tipoMime()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(nombre).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(archivo.contenido());
    }
}
