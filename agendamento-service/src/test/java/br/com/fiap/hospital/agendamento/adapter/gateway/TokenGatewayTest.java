package br.com.fiap.hospital.agendamento.adapter.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import br.com.fiap.hospital.agendamento.adapter.presenter.AuthPresenterAcesso;
import br.com.fiap.hospital.agendamento.adapter.service.data.TokenData;
import br.com.fiap.hospital.agendamento.domain.entity.usuario.Perfil;
import br.com.fiap.hospital.agendamento.domain.entity.usuario.Usuario;

/** Domínio → claims: {@code roles} vai sem o prefixo; a authority do verificador o recoloca (research R9). */
class TokenGatewayTest {

    private static final Instant EMITIDO = Instant.parse("2026-12-19T14:00:00Z");
    private static final Instant EXPIRA = Instant.parse("2026-12-19T15:00:00Z");

    @Test
    void montaOsClaimsDoContrato() {
        UUID id = UUID.fromString("d1000000-0000-4000-8000-000000000002");
        Usuario enfermeira = Usuario.reconstituir(id, "enf.ana", "$2a$10$hash", Perfil.ENFERMEIRO,
                null, null, UUID.fromString("c1000000-0000-4000-8000-000000000001"));
        AtomicReference<TokenData> recebido = new AtomicReference<>();

        String token = TokenGateway.create(dados -> {
            recebido.set(dados);
            return "assinado";
        }).emitir(enfermeira, EMITIDO, EXPIRA);

        assertThat(token).isEqualTo("assinado");
        assertThat(recebido.get()).isEqualTo(new TokenData("enf.ana", id.toString(), List.of("ENFERMEIRO"), null,
                "agendamento-service", EMITIDO, EXPIRA));
    }

    @Test
    void rolesNuncaLevaOPrefixo() {
        for (Perfil perfil : Perfil.values()) {
            assertThat(perfil.name()).doesNotStartWith("ROLE_");
        }
        assertThat(AuthPresenterAcesso.authorityDe(Perfil.MEDICO)).isEqualTo("ROLE_MEDICO");
    }
}
