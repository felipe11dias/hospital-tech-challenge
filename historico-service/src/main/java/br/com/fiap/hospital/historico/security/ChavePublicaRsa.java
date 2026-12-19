package br.com.fiap.hospital.historico.security;

import java.io.IOException;
import java.io.InputStream;
import java.security.interfaces.RSAPublicKey;

import org.springframework.core.io.Resource;
import org.springframework.security.converter.RsaKeyConverters;

/**
 * A chave pública que confere a assinatura do token do agendamento (ADR-007; F1 FR-011). Sem ela
 * o histórico não sobe, em vez de recusar todo token sem dizer por quê.
 */
final class ChavePublicaRsa {

    private ChavePublicaRsa() {
    }

    /**
     * Lê a chave pública X.509 em PEM (cabeçalho {@code BEGIN PUBLIC KEY}, o que o
     * {@code openssl pkey -pubout} grava).
     *
     * @throws IllegalStateException se o arquivo faltar, não puder ser lido ou não for uma chave
     *         pública RSA nesse formato
     */
    static RSAPublicKey carregar(Resource chavePublica) {
        if (chavePublica == null || !chavePublica.exists() || !chavePublica.isReadable()) {
            throw new IllegalStateException("Chave pública do JWT não encontrada em " + descrever(chavePublica)
                    + ". Gere o par com o OpenSSL (README) ou ajuste JWT_PUBLIC_KEY.");
        }
        try (InputStream conteudo = chavePublica.getInputStream()) {
            return RsaKeyConverters.x509().convert(conteudo);
        } catch (IOException | IllegalArgumentException erro) {
            throw new IllegalStateException("A chave pública do JWT em " + descrever(chavePublica)
                    + " não é uma chave RSA no formato X.509 (cabeçalho BEGIN PUBLIC KEY).", erro);
        }
    }

    private static String descrever(Resource recurso) {
        return recurso == null ? "(não configurada)" : recurso.getDescription();
    }
}
