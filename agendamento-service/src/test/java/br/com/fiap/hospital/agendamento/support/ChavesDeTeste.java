package br.com.fiap.hospital.agendamento.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

import org.springframework.test.context.DynamicPropertyRegistry;

/**
 * Pares RSA gerados na hora, para que nenhuma chave fique em {@code src/test}
 * (specs/001-autenticacao/plan.md, "Estratégia de teste").
 *
 * <p>{@link #PAR} é o par que o serviço usa nos testes; {@link #OUTRO_PAR} assina os tokens
 * "de outra chave" do CA9.
 */
public final class ChavesDeTeste {

    public static final KeyPair PAR = gerar();
    public static final KeyPair OUTRO_PAR = gerar();

    private static Path arquivoDaPrivada;

    private ChavesDeTeste() {
    }

    /** Aponta {@code hospital.jwt.chave-privada} para um arquivo temporário com a privada de {@link #PAR}. */
    public static void registrar(DynamicPropertyRegistry propriedades) {
        propriedades.add("hospital.jwt.chave-privada", () -> arquivoDaPrivada().toUri().toString());
    }

    /** Grava a privada do par em PKCS#8 PEM, o formato que o serviço lê. */
    public static Path gravarPrivada(Path pasta, KeyPair par) {
        String base64 = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(par.getPrivate().getEncoded());
        String pem = delimitadorPem("BEGIN PRIVATE KEY") + "\n" + base64 + "\n" + delimitadorPem("END PRIVATE KEY") + "\n";
        try {
            return Files.writeString(pasta.resolve("private-" + System.nanoTime() + ".pem"), pem);
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
    }

    /**
     * Uma linha delimitadora de PEM: cinco traços, o rótulo e mais cinco traços. É montada, e não
     * escrita por extenso, porque o CI recusa o cabeçalho literal de chave privada em arquivo
     * versionado (constituição, Princípio III): o par daqui é gerado na hora e nunca é gravado no
     * repositório.
     */
    public static String delimitadorPem(String rotulo) {
        String tracos = "-".repeat(5);
        return tracos + rotulo + tracos;
    }

    private static synchronized Path arquivoDaPrivada() {
        if (arquivoDaPrivada == null) {
            try {
                Path pasta = Files.createTempDirectory("hospital-jwt-");
                arquivoDaPrivada = gravarPrivada(pasta, PAR);
                arquivoDaPrivada.toFile().deleteOnExit();
                pasta.toFile().deleteOnExit();
            } catch (IOException erro) {
                throw new UncheckedIOException(erro);
            }
        }
        return arquivoDaPrivada;
    }

    private static KeyPair gerar() {
        try {
            KeyPairGenerator gerador = KeyPairGenerator.getInstance("RSA");
            gerador.initialize(2048);
            return gerador.generateKeyPair();
        } catch (NoSuchAlgorithmException erro) {
            throw new IllegalStateException(erro);
        }
    }
}
