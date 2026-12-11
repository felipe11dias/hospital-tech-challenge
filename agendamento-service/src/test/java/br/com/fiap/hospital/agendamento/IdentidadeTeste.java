package br.com.fiap.hospital.agendamento;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.test.context.DynamicPropertyRegistrar;

@TestConfiguration(proxyBeanMethods = false)
class IdentidadeTeste {
    static final UUID PACIENTE = UUID.fromString("00000000-0000-4000-8000-000000000001");
    static final UUID MEDICO = UUID.fromString("00000000-0000-4000-8000-000000000002");
    static final UUID OUTRO_MEDICO = UUID.fromString("00000000-0000-4000-8000-000000000003");
    private final KeyPair chaves;

    IdentidadeTeste() throws Exception {
        var gerador = KeyPairGenerator.getInstance("RSA");
        gerador.initialize(2048);
        chaves = gerador.generateKeyPair();
    }

    @Bean
    DynamicPropertyRegistrar contratoF1() throws Exception {
        var publica = Files.createTempFile("agendamento-publica-", ".pem");
        publica.toFile().deleteOnExit();
        Files.writeString(publica, "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getMimeEncoder().encodeToString(chaves.getPublic().getEncoded())
                + "\n-----END PUBLIC KEY-----\n");
        boolean faltaV2 = new PathMatchingResourcePatternResolver()
                .getResources("classpath*:db/migration/V2__*.sql").length == 0;
        return properties -> {
            properties.add("JWT_PUBLIC_KEY", () -> publica.toUri().toString());
            if (faltaV2) properties.add("spring.flyway.locations",
                    () -> "classpath:db/migration,classpath:f1-teste");
        };
    }

    String token(String perfil, UUID titular) {
        try {
            var claims = new JWTClaimsSet.Builder().subject("sprint2." + perfil)
                    .issuer("agendamento-service").claim("roles", List.of(perfil))
                    .expirationTime(Date.from(Instant.now().plusSeconds(300)));
            if (titular != null) claims.claim("pacienteId", titular.toString());
            var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims.build());
            jwt.sign(new RSASSASigner(chaves.getPrivate()));
            return jwt.serialize();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
