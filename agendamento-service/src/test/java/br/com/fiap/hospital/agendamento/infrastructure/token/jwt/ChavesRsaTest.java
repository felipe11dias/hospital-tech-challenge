package br.com.fiap.hospital.agendamento.infrastructure.token.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Signature;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.FileSystemResource;

import br.com.fiap.hospital.agendamento.support.ChavesDeTeste;

/** Carregamento da chave privada e derivação da pública (research R3, edge case de chave ausente). */
class ChavesRsaTest {

    @TempDir
    Path pasta;

    @Test
    void derivarAPublicaQueConfereAAssinaturaDaPrivada() throws Exception {
        ChavesRsa chaves = ChavesRsa.carregar(new FileSystemResource(ChavesDeTeste.gravarPrivada(pasta, ChavesDeTeste.PAR)));
        byte[] dado = "token".getBytes(StandardCharsets.UTF_8);

        Signature assinatura = Signature.getInstance("SHA256withRSA");
        assinatura.initSign(chaves.privada());
        assinatura.update(dado);
        byte[] assinado = assinatura.sign();

        Signature verificacao = Signature.getInstance("SHA256withRSA");
        verificacao.initVerify(chaves.publica());
        verificacao.update(dado);
        assertThat(verificacao.verify(assinado)).isTrue();
        assertThat(chaves.publica()).isEqualTo(ChavesDeTeste.PAR.getPublic());
    }

    @Test
    void recusarArquivoAusente() {
        assertThatThrownBy(() -> ChavesRsa.carregar(new FileSystemResource(pasta.resolve("nao-existe.pem"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("não encontrada")
                .hasMessageContaining("JWT_PRIVATE_KEY");
    }

    @Test
    void recusarPastaNoLugarDoArquivo() throws Exception {
        // O que o Docker Desktop no Windows monta quando o arquivo da chave não existe.
        Path pastaNoLugar = Files.createDirectory(pasta.resolve("private.pem"));

        assertThatThrownBy(() -> ChavesRsa.carregar(new FileSystemResource(pastaNoLugar)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("não encontrada");
    }

    @Test
    void recusarConteudoForaDoFormatoPkcs8() throws Exception {
        Path pkcs1 = Files.writeString(pasta.resolve("pkcs1.pem"), ChavesDeTeste.delimitadorPem("BEGIN RSA PRIVATE KEY")
                + "\nAAAA\n" + ChavesDeTeste.delimitadorPem("END RSA PRIVATE KEY") + "\n");

        assertThatThrownBy(() -> ChavesRsa.carregar(new FileSystemResource(pkcs1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PKCS#8");
    }

    @Test
    void recusarRecursoNaoConfigurado() {
        assertThatThrownBy(() -> ChavesRsa.carregar(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("não configurada");
    }
}
