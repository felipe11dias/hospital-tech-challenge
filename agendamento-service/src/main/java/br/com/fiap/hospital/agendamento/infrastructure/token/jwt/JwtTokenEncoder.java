package br.com.fiap.hospital.agendamento.infrastructure.token.jwt;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import br.com.fiap.hospital.agendamento.adapter.service.ITokenEncoder;
import br.com.fiap.hospital.agendamento.adapter.service.data.TokenData;

/**
 * Implementa {@link ITokenEncoder} sobre o {@link JwtEncoder} da {@link JwtKeyConfig}: cabeçalho
 * {@code RS256}, claims exatamente os do {@link TokenData} (contracts/jwt-claims.md; ADR-007).
 */
@Component
public class JwtTokenEncoder implements ITokenEncoder {

    private final JwtEncoder codificador;

    public JwtTokenEncoder(JwtEncoder codificador) {
        this.codificador = codificador;
    }

    @Override
    public String codificar(TokenData dados) {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .subject(dados.sub())
                .claim("uid", dados.uid())
                .claim("roles", dados.roles())
                .issuer(dados.iss())
                .issuedAt(dados.emitidoEm())
                .expiresAt(dados.expiraEm());
        if (dados.pacienteId() != null) {
            claims.claim("pacienteId", dados.pacienteId());
        }
        JwsHeader cabecalho = JwsHeader.with(SignatureAlgorithm.RS256).type("JWT").build();
        return codificador.encode(JwtEncoderParameters.from(cabecalho, claims.build())).getTokenValue();
    }
}
