package br.com.fiap.hospital.historico.support;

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
 * Pares RSA gerados na hora, para que nenhuma chave fique em {@code src/test} (research R16).
 * Cópia do apoio do agendamento, sem módulo comum (constituição, Princípio IV); aqui o serviço
 * recebe só a pública de {@link #PAR}, e {@link #OUTRO_PAR} assina os tokens "de outra chave".
 */
public final class ChavesDeTeste {

    public static final KeyPair PAR = gerar();
    public static final KeyPair OUTRO_PAR = gerar();

    private static Path arquivoDaPublica;

    private ChavesDeTeste() {
    }

    /** Aponta {@code hospital.jwt.chave-publica} para um arquivo temporário com a pública de {@link #PAR}. */
    public static void registrar(DynamicPropertyRegistry propriedades) {
        propriedades.add("hospital.jwt.chave-publica", () -> arquivoDaPublica().toUri().toString());
    }

    /** Grava a pública do par em X.509 PEM, o formato que o serviço lê. */
    public static Path gravarPublica(Path pasta, KeyPair par) {
        String base64 = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(par.getPublic().getEncoded());
        String pem = delimitadorPem("BEGIN PUBLIC KEY") + "\n" + base64 + "\n" + delimitadorPem("END PUBLIC KEY") + "\n";
        try {
            return Files.writeString(pasta.resolve("public-" + System.nanoTime() + ".pem"), pem);
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
    }

    /** Uma linha delimitadora de PEM: cinco traços, o rótulo e mais cinco traços. */
    public static String delimitadorPem(String rotulo) {
        String tracos = "-".repeat(5);
        return tracos + rotulo + tracos;
    }

    private static synchronized Path arquivoDaPublica() {
        if (arquivoDaPublica == null) {
            try {
                Path pasta = Files.createTempDirectory("hospital-jwt-");
                arquivoDaPublica = gravarPublica(pasta, PAR);
                arquivoDaPublica.toFile().deleteOnExit();
                pasta.toFile().deleteOnExit();
            } catch (IOException erro) {
                throw new UncheckedIOException(erro);
            }
        }
        return arquivoDaPublica;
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
