package br.com.fiap.hospital.scheduling.infrastructure.token.jwt;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Codificador e decodificador do JWT RS256 (ADR-007; specs/001-autenticacao/contracts/jwt-claims.md).
 *
 * <p>O decodificador confere a assinatura, a validade ({@code exp}, com a tolerância de relógio
 * padrão) e o emissor. A cadeia de segurança da API recebe o {@link JwtDecoder} pelo tipo, sem
 * conhecer este pacote; o Nimbus fica confinado aqui (regra {@code nimbus_only_in_token_module}).
 */
@Configuration(proxyBeanMethods = false)
public class JwtKeyConfig {

    /** Claim {@code iss} de todo token emitido pelo agendamento. */
    public static final String ISSUER = "scheduling-service";

    @Bean
    RsaKeys rsaKeys(@Value("${hospital.jwt.private-key}") Resource keyFile) {
        return RsaKeys.load(keyFile);
    }

    @Bean
    JwtEncoder jwtEncoder(RsaKeys keys) {
        return NimbusJwtEncoder.withKeyPair(keys.publicKey(), keys.privateKey()).build();
    }

    @Bean
    JwtDecoder jwtDecoder(RsaKeys keys) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(keys.publicKey()).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        return decoder;
    }
}
