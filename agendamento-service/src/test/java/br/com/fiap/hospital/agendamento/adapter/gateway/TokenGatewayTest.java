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
    void F1_CA5_tokenDoPacienteTrazPacienteId() {
        UUID maria = UUID.fromString("a1000000-0000-4000-8000-000000000001");
        Usuario paciente = Usuario.reconstituir(UUID.fromString("d1000000-0000-4000-8000-000000000003"),
                "paciente.maria", "$2a$10$hash", Perfil.PACIENTE, maria, null, null);

        TokenData dados = claimsDe(paciente);

        assertThat(dados.pacienteId()).isEqualTo(maria.toString());
        assertThat(dados.roles()).containsExactly("PACIENTE");
    }

    @Test
    void F1_CA6_tokenDoMedicoNaoTrazPacienteId() {
        Usuario medico = Usuario.reconstituir(UUID.fromString("d1000000-0000-4000-8000-000000000001"),
                "dr.house", "$2a$10$hash", Perfil.MEDICO, null, UUID.fromString("b1000000-0000-4000-8000-000000000001"), null);

        assertThat(claimsDe(medico).pacienteId()).isNull();
    }

    private static TokenData claimsDe(Usuario usuario) {
        AtomicReference<TokenData> recebido = new AtomicReference<>();
        TokenGateway.create(dados -> {
            recebido.set(dados);
            return "assinado";
        }).emitir(usuario, EMITIDO, EXPIRA);
        return recebido.get();
    }

    @Test
    void rolesNuncaLevaOPrefixo() {
        for (Perfil perfil : Perfil.values()) {
            assertThat(perfil.name()).doesNotStartWith("ROLE_");
        }
        assertThat(AuthPresenterAcesso.authorityDe(Perfil.MEDICO)).isEqualTo("ROLE_MEDICO");
    }
}
