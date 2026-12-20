package br.com.fiap.hospital.history.security;

import java.io.IOException;
import java.io.InputStream;
import java.security.interfaces.RSAPublicKey;

import org.springframework.core.io.Resource;
import org.springframework.security.converter.RsaKeyConverters;

/**
 * A chave pública que confere a assinatura do token do agendamento (ADR-007; F1 FR-011). Sem ela
 * o histórico não sobe, em vez de recusar todo token sem dizer por quê.
 */
final class RsaPublicKeyLoader {

    private RsaPublicKeyLoader() {
    }

    /**
     * Lê a chave pública X.509 em PEM (cabeçalho {@code BEGIN PUBLIC KEY}, o que o
     * {@code openssl pkey -pubout} grava).
     *
     * @throws IllegalStateException se o arquivo faltar, não puder ser lido ou não for uma chave
     *         pública RSA nesse formato
     */
    static RSAPublicKey load(Resource keyFile) {
        if (keyFile == null || !keyFile.exists() || !keyFile.isReadable()) {
            throw new IllegalStateException("Chave pública do JWT não encontrada em " + describe(keyFile)
                    + ". Gere o par com o OpenSSL (README) ou ajuste JWT_PUBLIC_KEY.");
        }
        try (InputStream content = keyFile.getInputStream()) {
            return RsaKeyConverters.x509().convert(content);
        } catch (IOException | IllegalArgumentException error) {
            throw new IllegalStateException("A chave pública do JWT em " + describe(keyFile)
                    + " não é uma chave RSA no formato X.509 (cabeçalho BEGIN PUBLIC KEY).", error);
        }
    }

    private static String describe(Resource resource) {
        return resource == null ? "(não configurada)" : resource.getDescription();
    }
}
