package bo.phishshield.qa.pruebas.application;

import bo.phishshield.qa.pruebas.domain.model.ArchivoEvidencia;
import bo.phishshield.qa.pruebas.domain.model.EvidenciaNoEncontradaException;
import bo.phishshield.qa.pruebas.domain.port.out.EvidenciasPort;

import java.util.Locale;
import java.util.UUID;

/**
 * Caso de uso: una captura de pantalla de un paso, para verla en el Centro
 * de Pruebas. Solo se entregan imagenes PNG de la carpeta de capturas de
 * ESA ejecucion ({id}/capturas/...): ni reportes, ni archivos de otra
 * ejecucion, ni rutas con "..". Requiere sesion (SeguridadConfig).
 */
public class ObtenerEvidenciaUseCase {

    private final EvidenciasPort evidencias;

    public ObtenerEvidenciaUseCase(EvidenciasPort evidencias) {
        this.evidencias = evidencias;
    }

    public ArchivoEvidencia ejecutar(UUID idEjecucion, String ruta) {
        String limpia = ruta == null ? "" : ruta.strip().replace('\\', '/');
        boolean esCapturaDeLaEjecucion = limpia.startsWith(idEjecucion + "/capturas/")
                && limpia.toLowerCase(Locale.ROOT).endsWith(".png")
                && !limpia.contains("..");
        if (!esCapturaDeLaEjecucion) {
            throw new EvidenciaNoEncontradaException(limpia);
        }
        return evidencias.leer(limpia).orElseThrow(() -> new EvidenciaNoEncontradaException(limpia));
    }
}
