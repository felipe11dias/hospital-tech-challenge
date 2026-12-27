package br.com.fiap.hospital.scheduling.infrastructure.token.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Signature;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.FileSystemResource;

import br.com.fiap.hospital.scheduling.support.TestKeys;

/** Carregamento da chave privada e derivação da pública (research R3, edge case de chave ausente). */
class RsaKeysTest {

    @TempDir
    Path folder;

    @Test
    void derivesPublicKeyThatVerifiesPrivateKeySignature() throws Exception {
        RsaKeys keys = RsaKeys.load(new FileSystemResource(TestKeys.writePrivateKey(folder, TestKeys.KEY_PAIR)));
        byte[] payload = "token".getBytes(StandardCharsets.UTF_8);

        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(keys.privateKey());
        signature.update(payload);
        byte[] signed = signature.sign();

        Signature verification = Signature.getInstance("SHA256withRSA");
        verification.initVerify(keys.publicKey());
        verification.update(payload);
        assertThat(verification.verify(signed)).isTrue();
        assertThat(keys.publicKey()).isEqualTo(TestKeys.KEY_PAIR.getPublic());
    }

    @Test
    void rejectsMissingFile() {
        assertThatThrownBy(() -> RsaKeys.load(new FileSystemResource(folder.resolve("nao-existe.pem"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("não encontrada")
                .hasMessageContaining("JWT_PRIVATE_KEY");
    }

    @Test
    void rejectsFolderInPlaceOfFile() throws Exception {
        // O que o Docker Desktop no Windows monta quando o arquivo da chave não existe.
        Path folderInPlace = Files.createDirectory(folder.resolve("private.pem"));

        assertThatThrownBy(() -> RsaKeys.load(new FileSystemResource(folderInPlace)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("não encontrada");
    }

    @Test
    void rejectsContentOutsidePkcs8Format() throws Exception {
        Path pkcs1 = Files.writeString(folder.resolve("pkcs1.pem"), TestKeys.pemDelimiter("BEGIN RSA PRIVATE KEY")
                + "\nAAAA\n" + TestKeys.pemDelimiter("END RSA PRIVATE KEY") + "\n");

        assertThatThrownBy(() -> RsaKeys.load(new FileSystemResource(pkcs1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PKCS#8");
    }

    @Test
    void rejectsUnconfiguredResource() {
        assertThatThrownBy(() -> RsaKeys.load(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("não configurada");
    }
}
