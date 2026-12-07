package bo.phishshield.qa.auth.infrastructure.security;

import bo.phishshield.qa.auth.domain.model.TokenAcceso;
import bo.phishshield.qa.auth.domain.port.out.TokenAccesoPort;
import bo.phishshield.qa.shared.infrastructure.security.JwtPropiedades;
import bo.phishshield.qa.shared.infrastructure.security.SeguridadConfig;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Emite el JWT de acceso, con el mismo patron que PhishShield:
 *   iss = phishshield-tqa   quien lo emitio (un token de PhishShield no sirve aqui)
 *   sub = usuario           el administrador del TQA
 *   iat / exp               emitido / vence
 * Firmado con HS256 y la clave QA_JWT_SECRET.
 */
public class JwtTokenAccesoAdapter implements TokenAccesoPort {

    private final JwtEncoder encoder;
    private final Duration duracion;

    public JwtTokenAccesoAdapter(JwtEncoder encoder, JwtPropiedades propiedades) {
        this.encoder = encoder;
        this.duracion = propiedades.duracionAcceso();
    }

    @Override
    public TokenAcceso emitir(String usuario) {
        Instant ahora = Instant.now();
        Instant vence = ahora.plus(duracion);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SeguridadConfig.EMISOR_JWT)
                .subject(usuario)
                .issuedAt(ahora)
                .expiresAt(vence)
                .build();

        // Sin este encabezado Nimbus intentaria firmar con RS256 (clave publica/privada)
        JwsHeader encabezado = JwsHeader.with(MacAlgorithm.HS256).build();

        String valor = encoder.encode(JwtEncoderParameters.from(encabezado, claims)).getTokenValue();
        return new TokenAcceso(valor, OffsetDateTime.ofInstant(vence, ZoneOffset.UTC));
    }
}
