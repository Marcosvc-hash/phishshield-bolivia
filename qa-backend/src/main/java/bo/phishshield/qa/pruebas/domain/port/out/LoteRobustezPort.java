package bo.phishshield.qa.pruebas.domain.port.out;

import bo.phishshield.qa.pruebas.domain.model.UrlEtiquetada;

import java.util.List;

/** Lee el lote etiquetado de robustez (qa_lote_robustez). */
public interface LoteRobustezPort {

    /** Las URL activas y aprobadas, en orden de carga. */
    List<UrlEtiquetada> listarActivasAprobadas();
}
