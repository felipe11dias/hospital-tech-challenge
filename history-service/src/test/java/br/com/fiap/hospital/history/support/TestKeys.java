package br.com.fiap.hospital.history.support;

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
 * recebe só a pública de {@link #KEY_PAIR}, e {@link #OTHER_PAIR} assina os tokens "de outra chave".
 */
public final class TestKeys {

    public static final KeyPair KEY_PAIR = generate();
    public static final KeyPair OTHER_PAIR = generate();

    private static Path publicKeyFile;

    private TestKeys() {
    }

    /** Aponta {@code hospital.jwt.public-key} para um arquivo temporário com a pública de {@link #KEY_PAIR}. */
    public static void register(DynamicPropertyRegistry properties) {
        properties.add("hospital.jwt.public-key", () -> publicKeyFile().toUri().toString());
    }

    /** Grava a pública do par em X.509 PEM, o formato que o serviço lê. */
    public static Path writePublicKey(Path folder, KeyPair keyPair) {
        String base64 = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(keyPair.getPublic().getEncoded());
        String pem = pemDelimiter("BEGIN PUBLIC KEY") + "\n" + base64 + "\n" + pemDelimiter("END PUBLIC KEY") + "\n";
        try {
            return Files.writeString(folder.resolve("public-" + System.nanoTime() + ".pem"), pem);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    /** Uma linha delimitadora de PEM: cinco traços, o rótulo e mais cinco traços. */
    public static String pemDelimiter(String label) {
        String dashes = "-".repeat(5);
        return dashes + label + dashes;
    }

    private static synchronized Path publicKeyFile() {
        if (publicKeyFile == null) {
            try {
                Path folder = Files.createTempDirectory("hospital-jwt-");
                publicKeyFile = writePublicKey(folder, KEY_PAIR);
                publicKeyFile.toFile().deleteOnExit();
                folder.toFile().deleteOnExit();
            } catch (IOException error) {
                throw new UncheckedIOException(error);
            }
        }
        return publicKeyFile;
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
