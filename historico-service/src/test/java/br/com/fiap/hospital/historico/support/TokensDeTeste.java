package br.com.fiap.hospital.historico.support;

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
 * assinados no teste com a privada de {@link ChavesDeTeste#PAR}: válido por perfil, expirado, de
 * outra chave, de outro emissor e adulterado (CA7 a CA10; research R16). Cópia do apoio do
 * agendamento, sem módulo comum (constituição, Princípio IV).
 */
public final class TokensDeTeste {

    public static final String EMISSOR = "agendamento-service";
    public static final UUID USUARIO_MEDICO = UUID.fromString("d1000000-0000-4000-8000-000000000001");
    public static final UUID USUARIO_ENFERMEIRO = UUID.fromString("d1000000-0000-4000-8000-000000000002");
    public static final UUID USUARIO_PACIENTE = UUID.fromString("d1000000-0000-4000-8000-000000000003");
    public static final UUID PACIENTE_MARIA = UUID.fromString("a1000000-0000-4000-8000-000000000001");

    private TokensDeTeste() {
    }

    public static String medico() {
        return assinar(ChavesDeTeste.PAR, claims("dr.house", USUARIO_MEDICO, "MEDICO", null, EMISSOR, Instant.now()));
    }

    public static String enfermeiro() {
        return assinar(ChavesDeTeste.PAR, claims("enf.ana", USUARIO_ENFERMEIRO, "ENFERMEIRO", null, EMISSOR, Instant.now()));
    }

    public static String paciente() {
        return assinar(ChavesDeTeste.PAR,
                claims("paciente.maria", USUARIO_PACIENTE, "PACIENTE", PACIENTE_MARIA, EMISSOR, Instant.now()));
    }

    /** Emitido há duas horas: venceu há uma, além da tolerância de relógio de 60 s. */
    public static String expirado() {
        return assinar(ChavesDeTeste.PAR, claims("dr.house", USUARIO_MEDICO, "MEDICO", null, EMISSOR,
                Instant.now().minus(Duration.ofHours(2))));
    }

    public static String deOutraChave() {
        return assinar(ChavesDeTeste.OUTRO_PAR, claims("dr.house", USUARIO_MEDICO, "MEDICO", null, EMISSOR, Instant.now()));
    }

    public static String deOutroEmissor() {
        return assinar(ChavesDeTeste.PAR, claims("dr.house", USUARIO_MEDICO, "MEDICO", null, "outro-servico", Instant.now()));
    }

    /** O payload de um token válido trocado por outro (perfil PACIENTE virando MEDICO), mantendo a assinatura. */
    public static String adulterado() {
        String[] valido = paciente().split("\\.");
        String[] outro = medico().split("\\.");
        return valido[0] + "." + outro[1] + "." + valido[2];
    }

    private static JwtClaimsSet claims(String login, UUID usuario, String perfil, UUID pacienteId,
                                       String emissor, Instant emitidoEm) {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .subject(login)
                .claim("uid", usuario.toString())
                .claim("roles", List.of(perfil))
                .issuer(emissor)
                .issuedAt(emitidoEm)
                .expiresAt(emitidoEm.plus(Duration.ofHours(1)));
        if (pacienteId != null) {
            claims.claim("pacienteId", pacienteId.toString());
        }
        return claims.build();
    }

    private static String assinar(KeyPair par, JwtClaimsSet claims) {
        return NimbusJwtEncoder.withKeyPair((RSAPublicKey) par.getPublic(), (RSAPrivateKey) par.getPrivate())
                .build()
                .encode(JwtEncoderParameters.from(claims))
                .getTokenValue();
    }
}
