package br.com.fiap.hospital.scheduling.infrastructure.token.jwt;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import br.com.fiap.hospital.scheduling.adapter.service.ITokenEncoder;
import br.com.fiap.hospital.scheduling.adapter.service.data.TokenData;

/**
 * Implementa {@link ITokenEncoder} sobre o {@link JwtEncoder} da {@link JwtKeyConfig}: cabeçalho
 * {@code RS256}, claims exatamente os do {@link TokenData} (contracts/jwt-claims.md; ADR-007).
 */
@Component
public class JwtTokenEncoder implements ITokenEncoder {

    private final JwtEncoder encoder;

    public JwtTokenEncoder(JwtEncoder encoder) {
        this.encoder = encoder;
    }

    @Override
    public String encode(TokenData data) {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .subject(data.sub())
                .claim("uid", data.uid())
                .claim("roles", data.roles())
                .issuer(data.iss())
                .issuedAt(data.issuedAt())
                .expiresAt(data.expiresAt());
        if (data.patientId() != null) {
            claims.claim("patientId", data.patientId());
        }
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).type("JWT").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }
}
