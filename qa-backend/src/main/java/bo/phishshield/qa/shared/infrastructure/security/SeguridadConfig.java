package bo.phishshield.qa.shared.infrastructure.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Spring Security del TQA, con el mismo patron que PhishShield:
 *
 * - Sin sesion de servidor (STATELESS): cada peticion trae su JWT en el
 *   encabezado Authorization: Bearer ...
 * - CSRF desactivado: ese ataque usa cookies y esta API no usa cookies.
 * - El JWT se firma y se valida con la misma clave HMAC (HS256).
 * - Solo POST /api/auth/login es publico; todo lo demas exige sesion.
 */
@Configuration
@EnableConfigurationProperties(JwtPropiedades.class)
public class SeguridadConfig {

    /** Distinto de "phishshield": un token de PhishShield no abre el TQA. */
    public static final String EMISOR_JWT = "phishshield-tqa";

    @Bean
    public SecurityFilterChain cadenaDeSeguridad(
            HttpSecurity http,
            Converter<Jwt, AbstractAuthenticationToken> jwtAUsuario,
            RespuestasSeguridad respuestas) throws Exception {

        http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(rutas -> rutas
                        // Preflight de CORS y pagina de error de Spring
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(rs -> rs
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAUsuario))
                        .authenticationEntryPoint(respuestas)
                        .accessDeniedHandler(respuestas))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(respuestas)
                        .accessDeniedHandler(respuestas));

        return http.build();
    }

    @Bean
    public JwtEncoder jwtEncoder(JwtPropiedades propiedades) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(clave(propiedades)));
    }

    /** Ademas de la firma y el vencimiento, exige que el token lo haya emitido el TQA. */
    @Bean
    public JwtDecoder jwtDecoder(JwtPropiedades propiedades) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(clave(propiedades))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(EMISOR_JWT));
        return decoder;
    }

    /** Solo el frontend del TQA (QA_CORS_ORIGENES, por defecto http://localhost:4300). */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${tqa.cors-origenes:http://localhost:4300}") List<String> origenes) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(origenes);
        cors.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setExposedHeaders(List.of("Content-Disposition"));

        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/api/**", cors);
        return fuente;
    }

    private static SecretKey clave(JwtPropiedades propiedades) {
        return new SecretKeySpec(propiedades.secreto().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }
}
