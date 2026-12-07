package bo.phishshield.qa.pruebas.application;

import bo.phishshield.qa.pruebas.domain.model.CasoCatalogo;
import bo.phishshield.qa.pruebas.domain.port.out.CatalogoCasosPort;
import bo.phishshield.qa.pruebas.domain.port.out.EjecutorPruebasPort;

import java.util.List;
import java.util.Set;

/**
 * Caso de uso: el catalogo de casos activos, indicando cuales ya tienen
 * una prueba programada. Requiere sesion (SeguridadConfig).
 */
public class ListarCatalogoUseCase {

    private final CatalogoCasosPort catalogo;
    private final EjecutorPruebasPort ejecutor;

    public ListarCatalogoUseCase(CatalogoCasosPort catalogo, EjecutorPruebasPort ejecutor) {
        this.catalogo = catalogo;
        this.ejecutor = ejecutor;
    }

    public List<CasoCatalogo> ejecutar() {
        Set<String> implementados = ejecutor.codigosImplementados();
        return catalogo.listarActivos().stream()
                .map(caso -> new CasoCatalogo(caso, implementados.contains(caso.codigo())))
                .toList();
    }
}
