package br.com.fiap.hospital.scheduling.infrastructure.token.jwt;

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
public final class RsaKeys {

    private final RSAPrivateKey privateKey;
    private final RSAPublicKey publicKey;

    private RsaKeys(RSAPrivateKey privateKey, RSAPublicKey publicKey) {
        this.privateKey = privateKey;
        this.publicKey = publicKey;
    }

    /**
     * Lê a chave privada PKCS#8 (cabeçalho {@code BEGIN PRIVATE KEY}, o que o {@code openssl genpkey}
     * grava) e deriva a pública.
     *
     * @throws IllegalStateException se o arquivo faltar, não puder ser lido ou não for uma chave
     *         RSA PKCS#8 com os parâmetros CRT
     */
    public static RsaKeys load(Resource keyFile) {
        if (keyFile == null || !keyFile.exists() || !keyFile.isReadable()) {
            throw new IllegalStateException("Chave privada do JWT não encontrada em " + describe(keyFile)
                    + ". Gere o par com o OpenSSL (README) ou ajuste JWT_PRIVATE_KEY.");
        }
        RSAPrivateKey privateKey = readPkcs8(keyFile);
        if (!(privateKey instanceof RSAPrivateCrtKey crt)) {
            throw new IllegalStateException("A chave privada do JWT não traz os parâmetros CRT; "
                    + "gere-a com openssl genpkey (README).");
        }
        return new RsaKeys(privateKey, derivePublicKey(crt.getModulus(), crt.getPublicExponent()));
    }

    public RSAPrivateKey privateKey() {
        return privateKey;
    }

    public RSAPublicKey publicKey() {
        return publicKey;
    }

    private static RSAPrivateKey readPkcs8(Resource keyFile) {
        try (InputStream content = keyFile.getInputStream()) {
            return RsaKeyConverters.pkcs8().convert(content);
        } catch (IOException | IllegalArgumentException error) {
            throw new IllegalStateException("A chave privada do JWT em " + describe(keyFile)
                    + " não é uma chave RSA no formato PKCS#8 (cabeçalho BEGIN PRIVATE KEY).", error);
        }
    }

    private static RSAPublicKey derivePublicKey(BigInteger modulus, BigInteger publicExponent) {
        try {
            return (RSAPublicKey) KeyFactory.getInstance("RSA")
                    .generatePublic(new RSAPublicKeySpec(modulus, publicExponent));
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("Não foi possível derivar a chave pública do JWT.", error);
        }
    }

    private static String describe(Resource resource) {
        return resource == null ? "(não configurada)" : resource.getDescription();
    }
}
