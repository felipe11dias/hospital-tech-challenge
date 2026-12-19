package br.com.fiap.hospital.agendamento.infrastructure.token.jwt;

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
 * conhecer este pacote; o Nimbus fica confinado aqui (regra {@code nimbus_so_no_modulo_de_token}).
 */
@Configuration(proxyBeanMethods = false)
public class JwtKeyConfig {

    /** Claim {@code iss} de todo token emitido pelo agendamento. */
    public static final String EMISSOR = "agendamento-service";

    @Bean
    ChavesRsa chavesRsa(@Value("${hospital.jwt.chave-privada}") Resource chavePrivada) {
        return ChavesRsa.carregar(chavePrivada);
    }

    @Bean
    JwtEncoder jwtEncoder(ChavesRsa chaves) {
        return NimbusJwtEncoder.withKeyPair(chaves.publica(), chaves.privada()).build();
    }

    @Bean
    JwtDecoder jwtDecoder(ChavesRsa chaves) {
        NimbusJwtDecoder decodificador = NimbusJwtDecoder.withPublicKey(chaves.publica()).build();
        decodificador.setJwtValidator(JwtValidators.createDefaultWithIssuer(EMISSOR));
        return decodificador;
    }
}
