package br.com.fiap.hospital.history.support;

import java.security.KeyPair;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Tokens com os mesmos claims que o agendamento emite (specs/001-autenticacao/contracts/jwt-claims.md),
 * assinados no teste com a privada de {@link TestKeys#KEY_PAIR}: válido por perfil, expirado, de
 * outra chave, de outro emissor e adulterado (CA7 a CA10; research R16). Cópia do apoio do
 * agendamento, sem módulo comum (constituição, Princípio IV).
 */
public final class TestTokens {

    public static final String ISSUER = "scheduling-service";
    public static final UUID DOCTOR_USER = UUID.fromString("d1000000-0000-4000-8000-000000000001");
    public static final UUID NURSE_USER = UUID.fromString("d1000000-0000-4000-8000-000000000002");
    public static final UUID PATIENT_USER = UUID.fromString("d1000000-0000-4000-8000-000000000003");
    public static final UUID PATIENT_MARIA = UUID.fromString("a1000000-0000-4000-8000-000000000001");

    private TestTokens() {
    }

    public static String doctor() {
        return sign(TestKeys.KEY_PAIR, claims("dr.house", DOCTOR_USER, "DOCTOR", null, ISSUER, Instant.now()));
    }

    public static String nurse() {
        return sign(TestKeys.KEY_PAIR, claims("enf.ana", NURSE_USER, "NURSE", null, ISSUER, Instant.now()));
    }

    public static String patient() {
        return sign(TestKeys.KEY_PAIR,
                claims("paciente.maria", PATIENT_USER, "PATIENT", PATIENT_MARIA, ISSUER, Instant.now()));
    }

    /** Emitido há duas horas: venceu há uma, além da tolerância de relógio de 60 s. */
    public static String expired() {
        return sign(TestKeys.KEY_PAIR, claims("dr.house", DOCTOR_USER, "DOCTOR", null, ISSUER,
                Instant.now().minus(Duration.ofHours(2))));
    }

    public static String fromAnotherKey() {
        return sign(TestKeys.OTHER_PAIR, claims("dr.house", DOCTOR_USER, "DOCTOR", null, ISSUER, Instant.now()));
    }

    public static String fromAnotherIssuer() {
        return sign(TestKeys.KEY_PAIR, claims("dr.house", DOCTOR_USER, "DOCTOR", null, "other-service", Instant.now()));
    }

    /** O payload de um token válido trocado por outro (perfil PATIENT virando DOCTOR), mantendo a assinatura. */
    public static String tampered() {
        String[] valid = patient().split("\\.");
        String[] other = doctor().split("\\.");
        return valid[0] + "." + other[1] + "." + valid[2];
    }

    private static JwtClaimsSet claims(String login, UUID user, String role, UUID patientId,
                                       String issuer, Instant issuedAt) {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .subject(login)
                .claim("uid", user.toString())
                .claim("roles", List.of(role))
                .issuer(issuer)
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(Duration.ofHours(1)));
        if (patientId != null) {
            claims.claim("patientId", patientId.toString());
        }
        return claims.build();
    }

    private static String sign(KeyPair keyPair, JwtClaimsSet claims) {
        return NimbusJwtEncoder.withKeyPair((RSAPublicKey) keyPair.getPublic(), (RSAPrivateKey) keyPair.getPrivate())
                .build()
                .encode(JwtEncoderParameters.from(claims))
                .getTokenValue();
    }
}
