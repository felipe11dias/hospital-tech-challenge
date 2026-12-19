package br.com.fiap.hospital.agendamento.infrastructure.token.jwt;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;

import org.springframework.core.io.Resource;
import org.springframework.security.converter.RsaKeyConverters;

/**
 * O par RSA do JWT, a partir só da chave privada (ADR-007; specs/001-autenticacao/research.md, R3).
 *
 * <p>A chave pública é derivada da privada ({@link RSAPrivateCrtKey} traz o módulo e o expoente
 * público): o agendamento recebe um único arquivo, e o histórico continua sendo o único com o
 * arquivo da pública. Arquivo ausente, ilegível ou fora do formato PKCS#8 impede o serviço de
 * subir, em vez de emitir tokens que ninguém consegue verificar (edge case da F1).
 */
public final class ChavesRsa {

    private final RSAPrivateKey privada;
    private final RSAPublicKey publica;

    private ChavesRsa(RSAPrivateKey privada, RSAPublicKey publica) {
        this.privada = privada;
        this.publica = publica;
    }

    /**
     * Lê a chave privada PKCS#8 (cabeçalho {@code BEGIN PRIVATE KEY}, o que o {@code openssl genpkey}
     * grava) e deriva a pública.
     *
     * @throws IllegalStateException se o arquivo faltar, não puder ser lido ou não for uma chave
     *         RSA PKCS#8 com os parâmetros CRT
     */
    public static ChavesRsa carregar(Resource chavePrivada) {
        if (chavePrivada == null || !chavePrivada.exists() || !chavePrivada.isReadable()) {
            throw new IllegalStateException("Chave privada do JWT não encontrada em " + descrever(chavePrivada)
                    + ". Gere o par com o OpenSSL (README) ou ajuste JWT_PRIVATE_KEY.");
        }
        RSAPrivateKey privada = lerPkcs8(chavePrivada);
        if (!(privada instanceof RSAPrivateCrtKey crt)) {
            throw new IllegalStateException("A chave privada do JWT não traz os parâmetros CRT; "
                    + "gere-a com openssl genpkey (README).");
        }
        return new ChavesRsa(privada, derivarPublica(crt.getModulus(), crt.getPublicExponent()));
    }

    public RSAPrivateKey privada() {
        return privada;
    }

    public RSAPublicKey publica() {
        return publica;
    }

    private static RSAPrivateKey lerPkcs8(Resource chavePrivada) {
        try (InputStream conteudo = chavePrivada.getInputStream()) {
            return RsaKeyConverters.pkcs8().convert(conteudo);
        } catch (IOException | IllegalArgumentException erro) {
            throw new IllegalStateException("A chave privada do JWT em " + descrever(chavePrivada)
                    + " não é uma chave RSA no formato PKCS#8 (cabeçalho BEGIN PRIVATE KEY).", erro);
        }
    }

    private static RSAPublicKey derivarPublica(BigInteger modulo, BigInteger expoentePublico) {
        try {
            return (RSAPublicKey) KeyFactory.getInstance("RSA")
                    .generatePublic(new RSAPublicKeySpec(modulo, expoentePublico));
        } catch (GeneralSecurityException erro) {
            throw new IllegalStateException("Não foi possível derivar a chave pública do JWT.", erro);
        }
    }

    private static String descrever(Resource recurso) {
        return recurso == null ? "(não configurada)" : recurso.getDescription();
    }
}
