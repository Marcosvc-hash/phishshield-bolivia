package bo.phishshield.qa.shared.infrastructure.security;

import bo.phishshield.qa.auth.infrastructure.config.AuthConfig;
import bo.phishshield.qa.auth.infrastructure.security.JwtUsuarioActualConverter;
import bo.phishshield.qa.auth.infrastructure.web.AuthController;
import bo.phishshield.qa.auth.infrastructure.web.AuthExceptionHandler;
import bo.phishshield.qa.shared.infrastructure.web.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Login y reglas de SeguridadConfig con JWT firmados de verdad y BCrypt real.
 * El hash del administrador se calcula al correr la prueba: no hay ninguna
 * contrasena ni hash guardado en el repositorio.
 */
@WebMvcTest(AuthController.class)
@Import({SeguridadConfig.class, RespuestasSeguridad.class, AuthConfig.class, JwtUsuarioActualConverter.class,
        AuthExceptionHandler.class, GlobalExceptionHandler.class})
class SeguridadRutasTest {

    private static final String USUARIO = "tqa@phishshield.bo";
    private static final String CONTRASENA = "ClaveSoloDePrueba-" + System.nanoTime();

    @DynamicPropertySource
    static void administrador(DynamicPropertyRegistry registro) {
        registro.add("tqa.admin.usuario", () -> USUARIO);
        registro.add("tqa.admin.hash", () -> new BCryptPasswordEncoder(10).encode(CONTRASENA));
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtEncoder encoder;

    private String login(String usuario, String contrasena, int estadoEsperado) throws Exception {
        MvcResult resultado = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"" + usuario + "\",\"contrasena\":\"" + contrasena + "\"}"))
                .andExpect(status().is(estadoEsperado))
                .andReturn();
        return resultado.getResponse().getContentAsString();
    }

    private static String token(String json) {
        return json.replaceAll(".*\"tokenAcceso\":\"([^\"]+)\".*", "$1");
    }

    private String tokenFirmado(String emisor, String usuario) {
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(emisor).subject(usuario)
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(600)).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @Test
    void sin_token_una_ruta_protegida_devuelve_401_en_json() throws Exception {
        mvc.perform(get("/api/qa/casos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.estado").value(401));
    }

    @Test
    void con_las_credenciales_correctas_el_token_abre_las_rutas() throws Exception {
        String respuesta = login(USUARIO, CONTRASENA, 200);
        assertTrue(respuesta.contains("\"usuario\":\"" + USUARIO + "\""));
        assertTrue(respuesta.contains("\"venceEn\""));

        mvc.perform(get("/api/auth/yo").header("Authorization", "Bearer " + token(respuesta)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario").value(USUARIO));
    }

    @Test
    void una_contrasena_incorrecta_devuelve_401_con_mensaje_generico() throws Exception {
        String respuesta = login(USUARIO, "incorrecta", 401);
        assertTrue(respuesta.contains("Usuario o contraseña incorrectos"));
        login("otro@phishshield.bo", CONTRASENA, 401);
    }

    @Test
    void un_login_sin_datos_devuelve_400() throws Exception {
        login("", "", 400);
    }

    @Test
    void un_token_alterado_devuelve_401() throws Exception {
        String alterado = token(login(USUARIO, CONTRASENA, 200)) + "x";

        mvc.perform(get("/api/auth/yo").header("Authorization", "Bearer " + alterado))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void un_token_emitido_por_phishshield_no_abre_el_tqa() throws Exception {
        mvc.perform(get("/api/auth/yo").header("Authorization", "Bearer " + tokenFirmado("phishshield", USUARIO)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void un_token_de_otro_usuario_no_sirve_aunque_la_firma_sea_valida() throws Exception {
        String ajeno = tokenFirmado(SeguridadConfig.EMISOR_JWT, "otro@phishshield.bo");

        mvc.perform(get("/api/auth/yo").header("Authorization", "Bearer " + ajeno))
                .andExpect(status().isUnauthorized());
    }
}
