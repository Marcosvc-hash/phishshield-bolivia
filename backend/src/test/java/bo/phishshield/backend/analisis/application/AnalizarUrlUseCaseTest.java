package bo.phishshield.backend.analisis.application;

import bo.phishshield.backend.analisis.domain.model.Alerta;
import bo.phishshield.backend.analisis.domain.model.Analisis;
import bo.phishshield.backend.analisis.domain.model.CanalAlerta;
import bo.phishshield.backend.analisis.domain.model.Severidad;
import bo.phishshield.backend.analisis.domain.model.DominioListado;
import bo.phishshield.backend.analisis.domain.model.DominioOficial;
import bo.phishshield.backend.analisis.domain.model.Indicador;
import bo.phishshield.backend.analisis.domain.model.OrigenAnalisis;
import bo.phishshield.backend.analisis.domain.model.PrediccionIa;
import bo.phishshield.backend.analisis.domain.model.Resultado;
import bo.phishshield.backend.analisis.domain.model.Sha256;
import bo.phishshield.backend.analisis.domain.model.TipoAnalisis;
import bo.phishshield.backend.analisis.domain.model.UrlInvalidaException;
import bo.phishshield.backend.analisis.domain.port.out.AnalisisRepositoryPort;
import bo.phishshield.backend.analisis.domain.port.out.CambiosListasPort;
import bo.phishshield.backend.analisis.domain.port.out.DominioOficialRepositoryPort;
import bo.phishshield.backend.analisis.domain.port.out.ListaBlancaRepositoryPort;
import bo.phishshield.backend.analisis.domain.port.out.ListaNegraRepositoryPort;
import bo.phishshield.backend.analisis.domain.port.out.ModeloIaPort;
import bo.phishshield.backend.analisis.domain.port.out.ModeloIaRepositoryPort;
import bo.phishshield.backend.analisis.domain.port.out.ReglaDeteccionRepositoryPort;
import bo.phishshield.backend.analisis.domain.service.ReglaAcortador;
import bo.phishshield.backend.analisis.domain.service.ReglaHomoglifo;
import bo.phishshield.backend.analisis.domain.service.ReglaIpLiteral;
import bo.phishshield.backend.analisis.domain.service.ReglaUserinfo;
import bo.phishshield.backend.analisis.domain.service.ReglaRutaSensible;
import bo.phishshield.backend.analisis.domain.service.ReglaSinHttps;
import bo.phishshield.backend.analisis.domain.service.ReglaSubdominios;
import bo.phishshield.backend.analisis.domain.service.ReglaTldSospechoso;
import bo.phishshield.backend.analisis.domain.service.ReglaUrl;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AnalizarUrlUseCaseTest {

    /** Reloj fijo: las pruebas de vigencia no dependen de la hora real. */
    private static final Clock RELOJ = Clock.fixed(
            Instant.parse("2026-10-11T16:00:00Z"), ZoneOffset.ofHours(-4));

    private static final String URL_BNB_FALSO = "http://bnb-bo-seguro.com/login/verificar-cuenta";

    // ---- Dobles de prueba: implementaciones en memoria de los puertos ----

    static class RepositorioEnMemoria implements AnalisisRepositoryPort {
        final List<Analisis> guardados = new ArrayList<>();
        /** Alertas por id de analisis, como alertas.id_analisis UNIQUE. */
        final Map<Long, Alerta> alertas = new HashMap<>();
        /** Hora con la que se guarda cada fila; las pruebas la adelantan para simular el paso del tiempo. */
        Clock reloj = RELOJ;

        @Override
        public Analisis guardar(Analisis analisis) {
            analisis.asignarIdentidad((long) (guardados.size() + 1),
                    UUID.randomUUID(), OffsetDateTime.now(reloj));
            guardados.add(analisis);
            return analisis;
        }

        @Override
        public Analisis guardarConAlerta(Analisis analisis, Alerta alerta) {
            Analisis guardado = guardar(analisis);
            if (alertas.putIfAbsent(guardado.getId(), alerta) != null) {
                throw new IllegalStateException("Alerta duplicada para el analisis " + guardado.getId());
            }
            return guardado;
        }

        /** Igual que el adaptador real: el mas reciente con ese hash (a igual fecha, el ultimo guardado). */
        @Override
        public Optional<Analisis> buscarPorHash(String contenidoHash) {
            return guardados.stream()
                    .filter(a -> a.getContenidoHash().equals(contenidoHash))
                    .max(Comparator.comparing(Analisis::getFechaAnalisis).thenComparing(Analisis::getId));
        }

        /** Igual que el adaptador real: null en usuario y empresa es el visitante anonimo. */
        @Override
        public Optional<Analisis> buscarPorHashDe(String contenidoHash, Long idUsuario, Long idEmpresa) {
            return guardados.stream()
                    .filter(a -> a.getContenidoHash().equals(contenidoHash))
                    .filter(a -> Objects.equals(a.getIdUsuario(), idUsuario)
                            && Objects.equals(a.getIdEmpresa(), idEmpresa))
                    .max(Comparator.comparing(Analisis::getFechaAnalisis).thenComparing(Analisis::getId));
        }

        @Override
        public Optional<Analisis> buscarPorUuid(UUID uuidPublico) {
            return guardados.stream()
                    .filter(a -> uuidPublico.equals(a.getUuidPublico()))
                    .findFirst();
        }

        @Override
        public List<Analisis> listarUltimos(int limite) {
            return List.copyOf(guardados);
        }
    }

    static class PesosFijos implements ReglaDeteccionRepositoryPort {
        @Override
        public Map<String, BigDecimal> pesosActivosPorCategoria(String categoria) {
            Map<String, BigDecimal> pesos = new HashMap<>();
            pesos.put("URL_IP_LITERAL", new BigDecimal("30.00"));
            pesos.put("URL_SIN_HTTPS", new BigDecimal("8.00"));
            pesos.put("URL_TYPOSQUATTING", new BigDecimal("45.00"));
            pesos.put("URL_TLD_SOSPECHOSO", new BigDecimal("12.00"));
            pesos.put("URL_SUBDOMINIOS", new BigDecimal("10.00"));
            pesos.put("URL_LISTA_NEGRA", new BigDecimal("70.00"));
            pesos.put("URL_RUTA_SENSIBLE", new BigDecimal("10.00"));
            pesos.put("IA_MODELO_URL", new BigDecimal("40.00"));
            pesos.put("URL_HOSTING_MARCA", new BigDecimal("50.00"));
            pesos.put("URL_USERINFO", new BigDecimal("45.00"));
            pesos.put("URL_HOMOGLIFO", new BigDecimal("40.00"));
            pesos.put("URL_ACORTADOR", new BigDecimal("15.00"));
            return pesos;
        }

        @Override
        public Set<String> codigosRegistrados() {
            return pesosActivosPorCategoria("url").keySet();
        }
    }

    static class DominiosFijos implements DominioOficialRepositoryPort {
        @Override
        public List<DominioOficial> listarActivos() {
            return List.of(
                    new DominioOficial("Banco Nacional de Bolivia", "bnb.com.bo"),
                    new DominioOficial("Banco Union", "bancounion.com.bo"),
                    new DominioOficial("Impuestos Nacionales", "impuestos.gob.bo"),
                    new DominioOficial("Banco BISA", "bisa.com"),
                    new DominioOficial("Banco Mercantil Santa Cruz", "bmsc.com.bo"),
                    new DominioOficial("Entel", "entel.bo"),
                    new DominioOficial("Ende", "ende.bo")
            );
        }
    }

    /** Arranca con visa.com y bnb.com.bo, como el seed; cada prueba puede vaciarla. */
    static class ListaBlancaEnMemoria implements ListaBlancaRepositoryPort {
        final List<DominioListado> dominios = new ArrayList<>(List.of(
                new DominioListado("visa.com", "Se parece a bisa.com, pero es legitimo"),
                new DominioListado("bnb.com.bo", "Dominio oficial verificado")
        ));

        @Override
        public List<DominioListado> listarActivos() {
            return List.copyOf(dominios);
        }
    }

    /** Arranca con la lista negra del seed; cada prueba puede vaciarla. */
    static class ListaNegraEnMemoria implements ListaNegraRepositoryPort {
        final List<DominioListado> dominios = new ArrayList<>(List.of(
                new DominioListado("bnb-bo-seguro.com", "Clon de la banca en linea del BNB"),
                new DominioListado("bancounion-verificacion.net", "Formulario falso de verificacion"),
                new DominioListado("impuestos-gob-bo.info", "Suplanta al SIN pidiendo datos de NIT")
        ));

        @Override
        public List<DominioListado> listarActivos() {
            return List.copyOf(dominios);
        }
    }

    /**
     * Doble del modelo de IA. Por defecto no responde, como si el servicio
     * estuviera apagado: asi las pruebas de reglas no dependen de la IA.
     */
    static class ModeloIaFalso implements ModeloIaPort {
        Optional<PrediccionIa> respuesta = Optional.empty();
        final List<String> consultadas = new ArrayList<>();

        @Override
        public Optional<PrediccionIa> predecir(String url) {
            consultadas.add(url);
            return respuesta;
        }

        void responder(String probabilidad, String... senales) {
            respuesta = Optional.of(new PrediccionIa(new BigDecimal(probabilidad), UMBRAL_IA,
                    List.of(senales), "phishshield-url-ia", "1.0.0"));
        }
    }

    static final BigDecimal UMBRAL_IA = new BigDecimal("0.5527");
    static final long ID_MODELO_REAL = 4L;

    /** modelos_ia con el modelo real registrado. */
    static class ModelosRegistrados implements ModeloIaRepositoryPort {
        @Override
        public Optional<Long> buscarId(String nombre, String version) {
            return "phishshield-url-ia".equals(nombre) && "1.0.0".equals(version)
                    ? Optional.of(ID_MODELO_REAL) : Optional.empty();
        }
    }

    /**
     * Doble de la fecha del ultimo cambio de listas. Por defecto nunca hubo
     * cambios, como una base recien creada.
     */
    static class CambiosListasEnMemoria implements CambiosListasPort {
        OffsetDateTime ultimo;

        @Override
        public Optional<OffsetDateTime> ultimoCambio() {
            return Optional.ofNullable(ultimo);
        }
    }

    // ---- Montaje ----

    private final RepositorioEnMemoria repositorio = new RepositorioEnMemoria();
    private final ListaNegraEnMemoria listaNegra = new ListaNegraEnMemoria();
    private final ListaBlancaEnMemoria listaBlanca = new ListaBlancaEnMemoria();
    private final ModeloIaFalso modeloIa = new ModeloIaFalso();
    private final CambiosListasEnMemoria cambiosListas = new CambiosListasEnMemoria();

    private AnalizarUrlUseCase casoDeUso() {
        List<ReglaUrl> base = List.of(
                new ReglaIpLiteral(),
                new ReglaSinHttps(),
                new ReglaTldSospechoso(),
                new ReglaSubdominios(),
                new ReglaRutaSensible(),
                new ReglaUserinfo(),
                new ReglaAcortador(),
                new ReglaHomoglifo()
        );
        return new AnalizarUrlUseCase(base, repositorio, new PesosFijos(),
                new DominiosFijos(), listaNegra, listaBlanca,
                modeloIa, new ModelosRegistrados(), cambiosListas, RELOJ);
    }

    private Analisis analizar(String url) {
        return analizarComo(url, 1L, 1L);
    }

    private Analisis analizarComo(String url, Long idUsuario, Long idEmpresa) {
        return casoDeUso().ejecutar(
                new ComandoAnalizarUrl(url, OrigenAnalisis.WEB, idUsuario, idEmpresa));
    }

    private static String detalle(Analisis analisis) {
        return analisis.getIndicadores().stream()
                .map(i -> i.codigoRegla() + "=" + i.aporte())
                .toList()
                .toString();
    }

    /** Usuario y empresa de la fila del seed: quien la "analizo". */
    private static final long USUARIO_SEED = 3L;
    private static final long EMPRESA_SEED = 1L;

    /** Simula la fila escrita a mano en 02_seed.sql, con la fecha indicada. */
    private Analisis filaDelSeed(OffsetDateTime fecha) {
        return Analisis.desdePersistencia(
                1L, UUID.randomUUID(), USUARIO_SEED, EMPRESA_SEED, 2L,
                TipoAnalisis.URL, OrigenAnalisis.EXTENSION,
                URL_BNB_FALSO, Sha256.de(URL_BNB_FALSO), "bnb-bo-seguro.com",
                new BigDecimal("94.50"), 180, fecha, null,
                List.of(
                        new Indicador("URL_TYPOSQUATTING", "bnb-bo-seguro.com ≈ bnb.com.bo", new BigDecimal("25.00")),
                        new Indicador("URL_SIN_HTTPS", "esquema http", new BigDecimal("8.00")),
                        new Indicador("URL_DOMINIO_NUEVO", "registrado hace 6 dias", new BigDecimal("15.00"))
                ));
    }

    // ---- Pruebas ----

    @Test
    void sitio_legitimo_queda_como_seguro() {
        Analisis resultado = analizar("https://www.bnb.com.bo/");

        assertEquals(Resultado.SEGURO, resultado.getResultado());
        assertEquals(0, resultado.getIndicadores().size());
        assertFalse(resultado.requiereAlerta());
    }

    @Test
    void dominio_que_imita_al_bnb_suma_typosquatting() {
        Analisis resultado = analizar(URL_BNB_FALSO);

        assertTrue(resultado.getIndicadores().stream()
                        .anyMatch(i -> i.codigoRegla().equals("URL_TYPOSQUATTING")),
                "Indicadores: " + detalle(resultado));

        assertTrue(resultado.getNivelRiesgo().compareTo(new BigDecimal("30")) > 0,
                "Riesgo=" + resultado.getNivelRiesgo() + " Indicadores: " + detalle(resultado));
    }

    @Test
    void dominio_en_lista_negra_queda_como_phishing() {
        Analisis resultado = analizar(URL_BNB_FALSO);

        assertEquals(Resultado.PHISHING, resultado.getResultado(),
                "Riesgo=" + resultado.getNivelRiesgo() + " Indicadores: " + detalle(resultado));
        assertTrue(resultado.getIndicadores().stream()
                        .anyMatch(i -> i.codigoRegla().equals("URL_LISTA_NEGRA")),
                "Indicadores: " + detalle(resultado));
        assertTrue(resultado.requiereAlerta());
    }

    /**
     * "bnb-bo-seguro.com." (con un punto al final) es el mismo sitio para el
     * navegador. Antes ese punto evitaba la lista negra y el veredicto bajaba
     * de phishing a sospechoso.
     */
    @Test
    void el_punto_final_del_dominio_no_evita_la_lista_negra() {
        Analisis resultado = analizar("http://bnb-bo-seguro.com./login");

        assertEquals(Resultado.PHISHING, resultado.getResultado(),
                "Riesgo=" + resultado.getNivelRiesgo() + " Indicadores: " + detalle(resultado));
        assertTrue(resultado.getIndicadores().stream()
                        .anyMatch(i -> i.codigoRegla().equals("URL_LISTA_NEGRA")),
                "Indicadores: " + detalle(resultado));
        assertEquals("bnb-bo-seguro.com", resultado.getDominio());
    }

    /**
     * Documenta una limitacion conocida: sin la lista negra, imitar a un banco
     * solo suma typosquatting (45 puntos desde la migracion V3; antes 25, que
     * daba seguro). Queda en sospechoso, nunca en phishing.
     * Si se recalibran los pesos, esta prueba debe cambiar a proposito.
     */
    @Test
    void sin_lista_negra_un_typosquatting_aislado_no_llega_a_phishing() {
        listaNegra.dominios.clear();

        // Sin "/login": se mide el typosquatting aislado, sin URL_RUTA_SENSIBLE
        Analisis resultado = analizar("https://bancounion-verificacion.net/");

        assertTrue(resultado.getIndicadores().stream()
                        .anyMatch(i -> i.codigoRegla().equals("URL_TYPOSQUATTING")),
                "Indicadores: " + detalle(resultado));
        assertEquals(new BigDecimal("45.00"), resultado.getNivelRiesgo());
        assertEquals(Resultado.SOSPECHOSO, resultado.getResultado(),
                "Riesgo=" + resultado.getNivelRiesgo() + " Indicadores: " + detalle(resultado));
    }

    @Test
    void un_analisis_vencido_se_vuelve_a_calcular() {
        Analisis delSeed = filaDelSeed(OffsetDateTime.now(RELOJ).minusDays(30));
        repositorio.guardados.add(delSeed);

        Analisis resultado = analizar(URL_BNB_FALSO);

        assertEquals(2, repositorio.guardados.size(), "Debio crear una fila nueva");
        assertNotEquals(delSeed.getId(), resultado.getId());
        assertEquals(Resultado.PHISHING, resultado.getResultado());
        assertFalse(resultado.getIndicadores().stream()
                        .anyMatch(i -> i.codigoRegla().equals("URL_DOMINIO_NUEVO")),
                "URL_DOMINIO_NUEVO no esta implementada; venia del seed: " + detalle(resultado));
    }

    /** El mismo usuario de la misma empresa vuelve a analizar: se le devuelve su fila. */
    @Test
    void un_analisis_reciente_se_reutiliza() {
        Analisis reciente = filaDelSeed(OffsetDateTime.now(RELOJ).minusHours(2));
        repositorio.guardados.add(reciente);

        Analisis resultado = analizarComo(URL_BNB_FALSO, USUARIO_SEED, EMPRESA_SEED);

        assertEquals(1, repositorio.guardados.size());
        assertSame(reciente, resultado);
    }

    // ---- Cache y cambios en las listas ----

    /**
     * El caso que motivo el cambio: alguien analiza una URL, sale sospechosa,
     * despues un admin pone el dominio en la lista negra. Si se reutilizara
     * el analisis guardado, la URL seguiria saliendo "sospechoso" hasta 24 h.
     */
    @Test
    void el_analisis_guardado_se_invalida_al_cambiar_la_lista_negra() {
        String url = "http://pagos-tigo-bo.xyz/recarga";
        listaNegra.dominios.clear();

        Analisis antes = analizar(url);
        assertNotEquals(Resultado.PHISHING, antes.getResultado(), "Sin lista negra: " + detalle(antes));

        // Un minuto despues, el admin agrega el dominio a la lista negra
        listaNegra.dominios.add(new DominioListado("pagos-tigo-bo.xyz", "Reportado por un usuario"));
        cambiosListas.ultimo = OffsetDateTime.now(RELOJ).plusMinutes(1);
        Analisis despues = casoDeUso(Clock.offset(RELOJ, java.time.Duration.ofMinutes(2))).ejecutar(
                new ComandoAnalizarUrl(url, OrigenAnalisis.WEB, 1L, 1L));

        assertEquals(2, repositorio.guardados.size(), "Debio recalcular, no reutilizar");
        assertNotSame(antes, despues);
        assertEquals(Resultado.PHISHING, despues.getResultado());
        assertTrue(despues.getIndicadores().stream().anyMatch(i -> i.codigoRegla().equals("URL_LISTA_NEGRA")));
    }

    @Test
    void un_cambio_de_listas_anterior_al_analisis_no_lo_invalida() {
        cambiosListas.ultimo = OffsetDateTime.now(RELOJ).minusHours(5);
        Analisis reciente = filaDelSeed(OffsetDateTime.now(RELOJ).minusHours(2));
        repositorio.guardados.add(reciente);

        assertSame(reciente, analizarComo(URL_BNB_FALSO, USUARIO_SEED, EMPRESA_SEED));
        assertEquals(1, repositorio.guardados.size());
    }

    @Test
    void un_cambio_de_listas_posterior_al_analisis_lo_invalida_aunque_tenga_menos_de_24_horas() {
        Analisis reciente = filaDelSeed(OffsetDateTime.now(RELOJ).minusHours(2));
        repositorio.guardados.add(reciente);
        cambiosListas.ultimo = OffsetDateTime.now(RELOJ).minusHours(1);

        Analisis resultado = analizar(URL_BNB_FALSO);

        assertNotSame(reciente, resultado);
        assertEquals(2, repositorio.guardados.size());
    }

    // ---- Cache con otro usuario u otra empresa (hallazgo 12) ----

    /**
     * El caso del hallazgo: antes el segundo usuario recibia la fila del
     * primero, y su analisis no quedaba ni en su historial ni en el panel de
     * su empresa. Ahora tiene su propia fila, con los mismos indicadores.
     */
    @Test
    void otro_usuario_recibe_su_propia_fila_con_los_indicadores_de_la_cache() {
        modeloIa.responder("0.90", "el dominio tiene 2 guiones");
        Analisis delPrimero = analizarComo(URL_BNB_FALSO, 1L, 1L);

        Analisis delSegundo = analizarComo(URL_BNB_FALSO, 2L, 2L);

        assertEquals(2, repositorio.guardados.size(), "Debio guardar una fila para el segundo usuario");
        assertNotEquals(delPrimero.getId(), delSegundo.getId());
        assertEquals(2L, delSegundo.getIdUsuario());
        assertEquals(2L, delSegundo.getIdEmpresa());
        // Mismo resultado, sin recalcular: la IA se consulto una sola vez
        assertEquals(delPrimero.getIndicadores(), delSegundo.getIndicadores());
        assertEquals(delPrimero.getNivelRiesgo(), delSegundo.getNivelRiesgo());
        assertEquals(1, modeloIa.consultadas.size(), "La copia no debe volver a consultar la IA");
        assertEquals(ID_MODELO_REAL, delSegundo.getIdModelo(), "Conserva el modelo que hizo el calculo");
        assertEquals(delPrimero.getFechaAnalisis(), delSegundo.getCalculadoEn());
        // La fila del primero no cambia de dueno
        assertEquals(1L, delPrimero.getIdUsuario());
    }

    /** Un usuario que cambio de empresa: el analisis nuevo debe contar para la empresa actual. */
    @Test
    void el_mismo_usuario_en_otra_empresa_tambien_recibe_su_propia_fila() {
        analizarComo(URL_BNB_FALSO, 1L, 1L);

        Analisis enOtraEmpresa = analizarComo(URL_BNB_FALSO, 1L, 2L);

        assertEquals(2, repositorio.guardados.size());
        assertEquals(2L, enOtraEmpresa.getIdEmpresa());
    }

    /** Cada fila no segura tiene su alerta: el admin de la segunda empresa debe enterarse. */
    @Test
    void la_copia_de_un_phishing_crea_la_alerta_de_la_nueva_empresa() {
        Analisis delPrimero = analizarComo(URL_BNB_FALSO, 1L, 1L);

        Analisis delSegundo = casoDeUso().ejecutar(
                new ComandoAnalizarUrl(URL_BNB_FALSO, OrigenAnalisis.PLUGIN_CORREO, 2L, 2L));

        assertEquals(2, repositorio.alertas.size());
        assertNotNull(repositorio.alertas.get(delPrimero.getId()));
        Alerta alertaSegundo = repositorio.alertas.get(delSegundo.getId());
        assertEquals(Severidad.CRITICA, alertaSegundo.severidad());
        assertEquals(CanalAlerta.EMAIL, alertaSegundo.canal(), "El canal sale del origen del pedido nuevo");
    }

    @Test
    void la_copia_de_un_sitio_seguro_no_crea_alerta() {
        analizarComo("https://www.bnb.com.bo/", 1L, 1L);
        analizarComo("https://www.bnb.com.bo/", 2L, 2L);

        assertEquals(2, repositorio.guardados.size());
        assertTrue(repositorio.alertas.isEmpty());
    }

    /** Sin usuario ni empresa no hay a nombre de quien registrar: los anonimos comparten la fila. */
    @Test
    void dos_visitantes_anonimos_comparten_la_misma_fila() {
        Analisis primero = analizarComo(URL_BNB_FALSO, null, null);
        Analisis segundo = analizarComo(URL_BNB_FALSO, null, null);

        assertSame(primero, segundo);
        assertEquals(1, repositorio.guardados.size());
        assertEquals(1, repositorio.alertas.size());
    }

    @Test
    void un_usuario_con_sesion_despues_de_un_anonimo_recibe_su_propia_fila() {
        analizarComo(URL_BNB_FALSO, null, null);

        Analisis conSesion = analizarComo(URL_BNB_FALSO, 1L, 1L);

        assertEquals(2, repositorio.guardados.size());
        assertEquals(1L, conSesion.getIdUsuario());
    }

    /**
     * Por que existe calculado_en: la copia se guarda con la fecha de hoy. Si la
     * vigencia se midiera desde esa fecha, cada copia renovaria las 24 h y una
     * URL consultada a diario por personas distintas no se recalcularia nunca.
     */
    @Test
    void las_copias_no_renuevan_la_vigencia_de_24_horas() {
        modeloIa.responder("0.90");
        analizarComo(URL_BNB_FALSO, 1L, 1L);                       // calculo a las 0 h

        repositorio.reloj = Clock.offset(RELOJ, java.time.Duration.ofHours(20));
        Analisis copia = casoDeUso(repositorio.reloj).ejecutar(
                new ComandoAnalizarUrl(URL_BNB_FALSO, OrigenAnalisis.WEB, 2L, 2L));   // copia a las 20 h
        assertEquals(OffsetDateTime.now(RELOJ), copia.getCalculadoEn());
        assertEquals(1, modeloIa.consultadas.size());

        repositorio.reloj = Clock.offset(RELOJ, java.time.Duration.ofHours(25));
        Analisis aLas25 = casoDeUso(repositorio.reloj).ejecutar(
                new ComandoAnalizarUrl(URL_BNB_FALSO, OrigenAnalisis.WEB, 3L, 3L));   // 25 h desde el calculo

        assertEquals(3, repositorio.guardados.size());
        assertNull(aLas25.getCalculadoEn(), "A las 25 h debio recalcular, no copiar la copia");
        assertEquals(2, modeloIa.consultadas.size(), "Recalcular vuelve a consultar la IA");
    }

    /** El mismo caso de uso con otro reloj, para simular el paso del tiempo. */
    private AnalizarUrlUseCase casoDeUso(Clock reloj) {
        return new AnalizarUrlUseCase(List.of(new ReglaSinHttps(), new ReglaTldSospechoso(), new ReglaRutaSensible()),
                repositorio, new PesosFijos(), new DominiosFijos(), listaNegra, listaBlanca,
                modeloIa, new ModelosRegistrados(), cambiosListas, reloj);
    }

    // ---- Ruta sensible ----

    @Test
    void una_ip_con_ruta_de_banca_queda_como_sospechosa() {
        Analisis resultado = analizar("http://192.168.1.50/banca/login");

        assertEquals(new BigDecimal("48.00"), resultado.getNivelRiesgo(), "Indicadores: " + detalle(resultado));
        assertEquals(Resultado.SOSPECHOSO, resultado.getResultado());
    }

    @Test
    void el_panel_de_un_router_sigue_siendo_seguro() {
        Analisis resultado = analizar("http://192.168.1.1");

        assertEquals(new BigDecimal("38.00"), resultado.getNivelRiesgo(), "Indicadores: " + detalle(resultado));
        assertEquals(Resultado.SEGURO, resultado.getResultado());
    }

    @Test
    void el_login_del_sitio_oficial_sigue_siendo_seguro() {
        Analisis resultado = analizar("https://www.bnb.com.bo/login");

        assertEquals(Resultado.SEGURO, resultado.getResultado(), "Indicadores: " + detalle(resultado));
        assertEquals(new BigDecimal("10.00"), resultado.getNivelRiesgo());
    }

    // ---- Lista blanca ----

    @Test
    void un_dominio_en_lista_blanca_queda_como_seguro() {
        Analisis resultado = analizar("https://www.visa.com");

        assertEquals(Resultado.SEGURO, resultado.getResultado(), "Indicadores: " + detalle(resultado));
        assertTrue(resultado.getIndicadores().isEmpty(), "Indicadores: " + detalle(resultado));
    }

    /** Sin la lista blanca, visa.com se confunde con bisa.com: es el falso positivo original. */
    @Test
    void sin_lista_blanca_visa_se_confunde_con_bisa() {
        listaBlanca.dominios.clear();

        Analisis resultado = analizar("https://www.visa.com");

        assertTrue(resultado.getIndicadores().stream()
                        .anyMatch(i -> i.codigoRegla().equals("URL_TYPOSQUATTING")),
                "Indicadores: " + detalle(resultado));
    }

    /**
     * ende.bo (ENDE) esta a distancia 2 de entel.bo: sin la lista blanca daba
     * sospechoso (45). La migracion V6 lo agrega a la lista blanca.
     */
    @Test
    void ende_en_la_lista_blanca_queda_como_seguro() {
        listaBlanca.dominios.add(new DominioListado("ende.bo", "Sitio oficial de ENDE"));

        Analisis resultado = analizar("https://www.ende.bo/");

        assertEquals(Resultado.SEGURO, resultado.getResultado(), "Indicadores: " + detalle(resultado));
        assertTrue(resultado.getIndicadores().isEmpty(), "Indicadores: " + detalle(resultado));
    }

    /**
     * bmcs.com.bo tambien esta a distancia 2 de un oficial (bmsc.com.bo), pero es
     * un ataque: la lista blanca corrige ende.bo sin aflojar la regla para todos.
     */
    @Test
    void bmcs_sigue_siendo_sospechoso_por_typosquatting() {
        listaBlanca.dominios.add(new DominioListado("ende.bo", "Sitio oficial de ENDE"));

        Analisis resultado = analizar("https://www.bmcs.com.bo/");

        assertTrue(resultado.getIndicadores().stream()
                        .anyMatch(i -> i.codigoRegla().equals("URL_TYPOSQUATTING")),
                "Indicadores: " + detalle(resultado));
        assertEquals(new BigDecimal("45.00"), resultado.getNivelRiesgo(), detalle(resultado));
        assertEquals(Resultado.SOSPECHOSO, resultado.getResultado());
    }

    // ---- Ende como entidad oficial (V7) ----

    /** El dominio oficial de una entidad nunca es typosquatting de esa entidad. */
    @Test
    void el_dominio_oficial_de_ende_queda_como_seguro() {
        Analisis resultado = analizar("https://www.ende.bo/");

        assertEquals(Resultado.SEGURO, resultado.getResultado(), "Indicadores: " + detalle(resultado));
        assertTrue(resultado.getIndicadores().isEmpty(), "Indicadores: " + detalle(resultado));
    }

    /** Solo con reglas: typosquatting 45 (marca 'ende') + TLD .xyz 12 = 57. */
    @Test
    void pagos_ende_xyz_sin_ia_queda_como_sospechoso() {
        Analisis resultado = analizar("https://pagos-ende.xyz/");

        assertTrue(resultado.getIndicadores().stream()
                        .anyMatch(i -> i.codigoRegla().equals("URL_TYPOSQUATTING")
                                && i.valor().contains("'ende' de Ende")),
                "Indicadores: " + detalle(resultado));
        assertEquals(new BigDecimal("57.00"), resultado.getNivelRiesgo(), detalle(resultado));
        assertEquals(Resultado.SOSPECHOSO, resultado.getResultado());
    }

    /**
     * Con la probabilidad real del modelo 1.0.0 para este host (0.9433):
     * 0.9433 x 40 = 37.73, que sube al piso de 40 por pasar de 0.90.
     * 57 + 40 = 97, phishing.
     */
    @Test
    void pagos_ende_xyz_con_ia_queda_como_phishing() {
        modeloIa.responder("0.9433", "el dominio contiene 'pagos'");

        Analisis resultado = analizar("https://pagos-ende.xyz/");

        assertEquals(new BigDecimal("40.00"), indicadorIa(resultado).orElseThrow().aporte());
        assertEquals(new BigDecimal("97.00"), resultado.getNivelRiesgo(), detalle(resultado));
        assertEquals(Resultado.PHISHING, resultado.getResultado());
    }

    // ---- Alertas ----

    @Test
    void un_phishing_crea_una_alerta_critica() {
        Analisis resultado = analizar(URL_BNB_FALSO);

        Alerta alerta = repositorio.alertas.get(resultado.getId());
        assertNotNull(alerta, "Riesgo=" + resultado.getNivelRiesgo());
        assertEquals(Severidad.CRITICA, alerta.severidad());
        assertEquals(CanalAlerta.EXTENSION, alerta.canal());
    }

    /** Typosquatting + sin HTTPS + TLD .xyz (45 + 8 + 12 = 65), fuera de la lista negra: sospechoso. */
    @Test
    void un_sospechoso_crea_una_alerta_media() {
        Analisis resultado = analizar("http://bnb-bo-seguro.xyz/promo");

        assertEquals(Resultado.SOSPECHOSO, resultado.getResultado(),
                "Riesgo=" + resultado.getNivelRiesgo() + " Indicadores: " + detalle(resultado));
        Alerta alerta = repositorio.alertas.get(resultado.getId());
        assertNotNull(alerta);
        assertEquals(Severidad.MEDIA, alerta.severidad());
    }

    @Test
    void un_sitio_seguro_no_crea_alerta() {
        analizar("https://www.bnb.com.bo/");

        assertEquals(1, repositorio.guardados.size());
        assertTrue(repositorio.alertas.isEmpty());
    }

    @Test
    void un_analisis_de_la_cache_no_duplica_la_alerta() {
        Analisis primero = analizar(URL_BNB_FALSO);
        Analisis segundo = analizar(URL_BNB_FALSO);

        assertSame(primero, segundo);
        assertEquals(1, repositorio.alertas.size());
    }

    @Test
    void lo_que_llega_por_el_plugin_de_correo_se_avisa_por_email() {
        Analisis resultado = casoDeUso().ejecutar(new ComandoAnalizarUrl(
                URL_BNB_FALSO, OrigenAnalisis.PLUGIN_CORREO, 1L, 1L));

        assertEquals(CanalAlerta.EMAIL, repositorio.alertas.get(resultado.getId()).canal());
    }

    @Test
    void el_analisis_queda_persistido() {
        analizar("https://premios-tigo-bo.xyz/sorteo");

        assertEquals(1, repositorio.guardados.size());
        assertNotNull(repositorio.guardados.get(0).getId());
        assertNotNull(repositorio.guardados.get(0).getUuidPublico());
    }

    @Test
    void la_segunda_vez_devuelve_el_analisis_cacheado() {
        Analisis primero = analizar("http://bnb-bo-seguro.com/login");
        Analisis segundo = analizar("http://bnb-bo-seguro.com/login");

        assertEquals(1, repositorio.guardados.size());
        assertEquals(primero.getId(), segundo.getId());
    }

    @Test
    void guarda_el_contexto_de_usuario_y_empresa() {
        Analisis resultado = analizar("http://192.168.1.50/banca");

        assertEquals(1L, resultado.getIdUsuario());
        assertEquals(1L, resultado.getIdEmpresa());
    }

    @Test
    void registra_el_tiempo_de_analisis() {
        Analisis resultado = analizar("https://sitio-cualquiera.com");

        assertNotNull(resultado.getTiempoMs());
        assertTrue(resultado.getTiempoMs() >= 0);
    }

    @Test
    void url_invalida_lanza_excepcion_de_dominio() {
        assertThrows(UrlInvalidaException.class, () -> analizar("no-es-una-url"));
        assertThrows(UrlInvalidaException.class, () -> analizar("ftp://archivos.com"));
    }

    @Test
    void comando_sin_url_es_rechazado() {
        assertThrows(IllegalArgumentException.class,
                () -> new ComandoAnalizarUrl("", OrigenAnalisis.WEB, 1L, 1L));
    }

    // ---- Modelo de IA ----

    private static Optional<Indicador> indicadorIa(Analisis analisis) {
        return analisis.getIndicadores().stream()
                .filter(i -> i.codigoRegla().equals("IA_MODELO_URL"))
                .findFirst();
    }

    /** Sin reglas activadas: el puntaje es solo el de la IA, 0.85 x 40 = 34. */
    @Test
    void con_ia_sobre_el_umbral_suma_probabilidad_por_peso() {
        modeloIa.responder("0.85", "tiene 3 subdominios", "el dominio contiene 'login'", "el dominio es largo");

        Analisis resultado = analizar("https://pagos-cuenta-segura.com/");

        Indicador ia = indicadorIa(resultado).orElseThrow(() -> new AssertionError(detalle(resultado)));
        assertEquals(new BigDecimal("34.00"), ia.aporte());
        assertEquals(new BigDecimal("34.00"), resultado.getNivelRiesgo(), detalle(resultado));
        assertTrue(ia.valor().contains("85%"), ia.valor());
        assertTrue(ia.valor().contains("tiene 3 subdominios"), ia.valor());
        assertEquals(ID_MODELO_REAL, resultado.getIdModelo());
    }

    @Test
    void la_ia_se_suma_a_las_reglas() {
        modeloIa.responder("0.80", "el dominio tiene 2 guiones");

        // Typosquatting 45 (bnb-bo-seguro.com fuera de la lista negra) + IA 0.80 x 40 = 77
        listaNegra.dominios.clear();
        Analisis resultado = analizar("https://bnb-bo-seguro.com/");

        assertEquals(new BigDecimal("77.00"), resultado.getNivelRiesgo(), detalle(resultado));
        assertEquals(Resultado.PHISHING, resultado.getResultado());
    }

    /** Bajo el umbral la IA no aporta, pero participo: el analisis guarda el modelo. */
    @Test
    void con_ia_bajo_el_umbral_no_suma_puntos() {
        modeloIa.responder("0.40", "el dominio es largo");

        Analisis resultado = analizar("https://pagos-cuenta-segura.com/");

        assertTrue(indicadorIa(resultado).isEmpty(), detalle(resultado));
        assertEquals(0, resultado.getNivelRiesgo().compareTo(BigDecimal.ZERO));
        assertEquals(ID_MODELO_REAL, resultado.getIdModelo());
    }

    /** El adaptador real devuelve vacio cuando el servicio falla o tarda mas de 2 s. */
    @Test
    void con_ia_caida_el_analisis_sigue_solo_con_las_reglas() {
        // modeloIa no responde (Optional.empty). Typosquatting 45 + sin HTTPS 8 + ruta 10 = 63
        listaNegra.dominios.clear();
        Analisis resultado = analizar("http://bnb-bo-seguro.com/login");

        assertEquals(1, modeloIa.consultadas.size(), "Debio intentar consultar la IA");
        assertEquals(new BigDecimal("63.00"), resultado.getNivelRiesgo(), detalle(resultado));
        assertEquals(Resultado.SOSPECHOSO, resultado.getResultado());
        assertTrue(indicadorIa(resultado).isEmpty());
        assertNull(resultado.getIdModelo());
        assertEquals(1, repositorio.guardados.size());
    }

    @Test
    void sin_fila_en_reglas_deteccion_la_ia_aporta_cero() {
        modeloIa.responder("0.95");
        AnalizarUrlUseCase sinPesoIa = new AnalizarUrlUseCase(
                List.of(new ReglaSinHttps()), repositorio,
                new ReglaDeteccionRepositoryPort() {
                    @Override
                    public Map<String, BigDecimal> pesosActivosPorCategoria(String categoria) {
                        return Map.of();
                    }

                    @Override
                    public Set<String> codigosRegistrados() {
                        return Set.of();
                    }
                },
                new DominiosFijos(), listaNegra, listaBlanca, modeloIa, new ModelosRegistrados(),
                cambiosListas, RELOJ);

        Analisis resultado = sinPesoIa.ejecutar(
                new ComandoAnalizarUrl("https://pagos-cuenta-segura.com/", OrigenAnalisis.WEB, 1L, 1L));

        assertEquals(new BigDecimal("0.00"), indicadorIa(resultado).orElseThrow().aporte());
    }

    /** En el dataset todas las IP eran phishing: la IA no se consulta y decide URL_IP_LITERAL. */
    @Test
    void una_ip_literal_no_consulta_la_ia() {
        modeloIa.responder("1.00", "usa una direccion IP en lugar de un dominio");

        Analisis resultado = analizar("http://192.168.1.1");

        assertTrue(modeloIa.consultadas.isEmpty(), "Consulto la IA para una IP literal");
        assertEquals(new BigDecimal("38.00"), resultado.getNivelRiesgo(), detalle(resultado));
        assertEquals(Resultado.SEGURO, resultado.getResultado());
        assertNull(resultado.getIdModelo());
    }

    @Test
    void un_dominio_de_la_lista_blanca_no_consulta_la_ia() {
        modeloIa.responder("0.99", "no deberia usarse");

        Analisis resultado = analizar("https://www.bnb.com.bo/PortalBNB/Principal/BancaPersonas");

        assertTrue(modeloIa.consultadas.isEmpty(), "Consulto la IA para un dominio de la lista blanca");
        assertTrue(indicadorIa(resultado).isEmpty());
        assertNull(resultado.getIdModelo());
        assertEquals(Resultado.SEGURO, resultado.getResultado());
    }

    /**
     * La lista blanca compara el dominio registrable exacto: que el host
     * empiece con "bnb.com.bo." no lo hace oficial.
     */
    @Test
    void un_dominio_oficial_usado_como_subdominio_si_consulta_la_ia() {
        modeloIa.responder("1.00", "tiene 5 subdominios (bnb.com.bo.verificar.cuenta)");

        Analisis resultado = analizar("http://bnb.com.bo.verificar.cuenta.segura-login.xyz/");

        assertEquals(List.of("http://bnb.com.bo.verificar.cuenta.segura-login.xyz/"), modeloIa.consultadas);
        assertEquals(new BigDecimal("40.00"), indicadorIa(resultado).orElseThrow().aporte());
        assertEquals(ID_MODELO_REAL, resultado.getIdModelo());
    }

    /** Con 0.98 x 40 = 39,2 el sitio salia seguro; desde 0.90 la IA aporta al menos 40. */
    @Test
    void con_ia_muy_segura_el_sitio_queda_al_menos_sospechoso() {
        modeloIa.responder("0.98");

        Analisis resultado = analizar("https://pagos-cuenta-segura.com/");

        assertEquals(new BigDecimal("40.00"), resultado.getNivelRiesgo(), detalle(resultado));
        assertEquals(Resultado.SOSPECHOSO, resultado.getResultado());
    }

    // ---- Casos dificiles de la Etapa 2 (2026-12-07) ----

    @Test
    void hosting_gratuito_con_la_marca_del_banco_queda_como_sospechoso_sin_ia() {
        // URL_HOSTING_MARCA 50 + typosquatting 45 (bancounion es la etiqueta del registrable) + ruta 10
        Analisis resultado = analizar("https://bancounion.netlify.app/login");

        assertTrue(detalle(resultado).contains("URL_HOSTING_MARCA=50"), detalle(resultado));
        assertEquals(Resultado.PHISHING, resultado.getResultado(), detalle(resultado));
    }

    @Test
    void la_marca_en_la_ruta_de_sites_google_tambien_cuenta() {
        Analisis resultado = analizar("https://sites.google.com/view/bnb-bancaonline");

        assertEquals(new BigDecimal("50.00"), resultado.getNivelRiesgo(), detalle(resultado));
        assertEquals(Resultado.SOSPECHOSO, resultado.getResultado());
    }

    @Test
    void la_arroba_antes_del_host_queda_como_sospechosa() {
        // URL_USERINFO 45 + ruta 10; el host real es evil-site.com
        Analisis resultado = analizar("https://bnb.com.bo@evil-site.com/login");

        assertEquals("evil-site.com", resultado.getDominio());
        assertEquals(new BigDecimal("55.00"), resultado.getNivelRiesgo(), detalle(resultado));
        assertEquals(Resultado.SOSPECHOSO, resultado.getResultado());
    }

    @Test
    void una_ip_en_decimal_se_reconoce_y_no_consulta_la_ia() {
        modeloIa.responder("0.99");

        // IP 30 + sin HTTPS 8 + ruta 10 = 48
        Analisis resultado = analizar("http://3232235777/login");

        assertTrue(modeloIa.consultadas.isEmpty());
        assertEquals(new BigDecimal("48.00"), resultado.getNivelRiesgo(), detalle(resultado));
        assertEquals(Resultado.SOSPECHOSO, resultado.getResultado());
    }

    @Test
    void la_b_cirilica_ya_no_es_error_400_sino_sospechoso() {
        // Homoglifo 40 + ruta 10; la IA recibe el host en punycode
        Analisis resultado = analizar("https://bnЬ.com.bo/login");

        assertEquals("xn--bn-nnc.com.bo", resultado.getDominio());
        assertEquals(List.of("https://xn--bn-nnc.com.bo/login"), modeloIa.consultadas);
        assertEquals(new BigDecimal("50.00"), resultado.getNivelRiesgo(), detalle(resultado));
        assertEquals(Resultado.SOSPECHOSO, resultado.getResultado());
    }

    @Test
    void el_acortador_avisa_con_peso_bajo() {
        Analisis resultado = analizar("https://bit.ly/3abcd");

        assertEquals(new BigDecimal("15.00"), resultado.getNivelRiesgo(), detalle(resultado));
        assertEquals(Resultado.SEGURO, resultado.getResultado());
    }

    @Test
    void sin_esquema_se_antepone_https() {
        Analisis oficial = analizar("bnb.com.bo/login");
        Analisis negra = analizar("bnb-bo-seguro.com");

        assertEquals("https://bnb.com.bo/login", oficial.getContenido());
        assertEquals(Resultado.SEGURO, oficial.getResultado(), detalle(oficial));
        assertEquals(Resultado.PHISHING, negra.getResultado(), detalle(negra));
    }

    // ---- Cache: solicitante y URL normalizada (D3) ----

    /** A pide, B pide la misma URL, A vuelve a pedirla: 2 filas, no 3. */
    @Test
    void con_a_b_a_el_primer_usuario_recibe_su_propia_fila_sin_crear_otra() {
        Analisis deA = analizarComo(URL_BNB_FALSO, 10L, 1L);
        Analisis deB = analizarComo(URL_BNB_FALSO, 20L, 2L);
        Analisis otraVezA = analizarComo(URL_BNB_FALSO, 10L, 1L);

        assertEquals(2, repositorio.guardados.size());
        assertNotEquals(deA.getId(), deB.getId());
        assertEquals(deA.getId(), otraVezA.getId());
        assertEquals(2, repositorio.alertas.size(), "Cada fila con su alerta, sin duplicar");
    }

    @Test
    void con_a_b_a_entre_anonimo_y_usuario_tampoco_se_duplica() {
        analizarComo(URL_BNB_FALSO, null, null);
        analizarComo(URL_BNB_FALSO, 10L, 1L);
        analizarComo(URL_BNB_FALSO, null, null);

        assertEquals(2, repositorio.guardados.size());
    }

    @Test
    void la_cache_compara_la_url_normalizada() {
        Analisis primera = analizar("https://pagos-cuenta-segura.com");
        Analisis segunda = analizar("HTTPS://Pagos-Cuenta-Segura.COM/");

        assertEquals(1, repositorio.guardados.size());
        assertEquals(primera.getId(), segunda.getId());
        assertEquals(Sha256.de("https://pagos-cuenta-segura.com/"), primera.getContenidoHash());
    }

    @Test
    void cada_regla_nueva_tiene_su_codigo_registrado() {
        List<String> codigos = casoDeUso().codigosDeReglas();

        assertTrue(codigos.containsAll(List.of("URL_HOSTING_MARCA", "URL_USERINFO",
                "URL_HOMOGLIFO", "URL_ACORTADOR")), codigos.toString());
    }
}
