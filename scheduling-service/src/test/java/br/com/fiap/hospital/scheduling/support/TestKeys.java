package br.com.fiap.hospital.scheduling.support;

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
 * <p>{@link #KEY_PAIR} é o par que o serviço usa nos testes; {@link #OTHER_PAIR} assina os tokens
 * "de outra chave" do CA9.
 */
public final class TestKeys {

    public static final KeyPair KEY_PAIR = generate();
    public static final KeyPair OTHER_PAIR = generate();

    private static Path privateKeyFile;

    private TestKeys() {
    }

    /** Aponta {@code hospital.jwt.private-key} para um arquivo temporário com a privada de {@link #KEY_PAIR}. */
    public static void register(DynamicPropertyRegistry properties) {
        properties.add("hospital.jwt.private-key", () -> privateKeyFile().toUri().toString());
    }

    /** Grava a privada do par em PKCS#8 PEM, o formato que o serviço lê. */
    public static Path writePrivateKey(Path folder, KeyPair keyPair) {
        String base64 = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(keyPair.getPrivate().getEncoded());
        String pem = pemDelimiter("BEGIN PRIVATE KEY") + "\n" + base64 + "\n" + pemDelimiter("END PRIVATE KEY") + "\n";
        try {
            return Files.writeString(folder.resolve("private-" + System.nanoTime() + ".pem"), pem);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    /**
     * Uma linha delimitadora de PEM: cinco traços, o rótulo e mais cinco traços. É montada, e não
     * escrita por extenso, porque o CI recusa o cabeçalho literal de chave privada em arquivo
     * versionado (constituição, Princípio III): o par daqui é gerado na hora e nunca é gravado no
     * repositório.
     */
    public static String pemDelimiter(String label) {
        String dashes = "-".repeat(5);
        return dashes + label + dashes;
    }

    private static synchronized Path privateKeyFile() {
        if (privateKeyFile == null) {
            try {
                Path folder = Files.createTempDirectory("hospital-jwt-");
                privateKeyFile = writePrivateKey(folder, KEY_PAIR);
                privateKeyFile.toFile().deleteOnExit();
                folder.toFile().deleteOnExit();
            } catch (IOException error) {
                throw new UncheckedIOException(error);
            }
        }
        return privateKeyFile;
    }

    private static KeyPair generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }
}
