package br.com.fiap.hospital.agendamento.adapter.gateway;

import java.util.Objects;
import java.util.Optional;

import br.com.fiap.hospital.agendamento.adapter.datasource.IUsuarioDataSource;
import br.com.fiap.hospital.agendamento.adapter.datasource.data.UsuarioData;
import br.com.fiap.hospital.agendamento.application.gateway.IUsuarioGateway;
import br.com.fiap.hospital.agendamento.domain.entity.usuario.Perfil;
import br.com.fiap.hospital.agendamento.domain.entity.usuario.Usuario;

/**
 * Traduz o usuário gravado para o domínio: {@code ROLE_MEDICO} vira {@link Perfil#MEDICO}
 * (ADR-013; research R9). Um perfil fora do enum é dado corrompido, não credencial errada.
 */
public final class UsuarioGateway implements IUsuarioGateway {

    static final String PREFIXO = "ROLE_";

    private final IUsuarioDataSource origem;

    private UsuarioGateway(IUsuarioDataSource origem) {
        this.origem = Objects.requireNonNull(origem, "Origem de dados de usuário inválida");
    }

    public static UsuarioGateway create(IUsuarioDataSource origem) {
        return new UsuarioGateway(origem);
    }

    @Override
    public Optional<Usuario> buscarPorLogin(String login) {
        return origem.buscarPorLogin(login).map(UsuarioGateway::paraDominio);
    }

    static Perfil perfilDe(String nomeGravado) {
        if (nomeGravado == null || !nomeGravado.startsWith(PREFIXO)) {
            throw new IllegalStateException("Perfil gravado fora do padrão ROLE_*: " + nomeGravado);
        }
        try {
            return Perfil.valueOf(nomeGravado.substring(PREFIXO.length()));
        } catch (IllegalArgumentException desconhecido) {
            throw new IllegalStateException("Perfil gravado desconhecido: " + nomeGravado, desconhecido);
        }
    }

    private static Usuario paraDominio(UsuarioData dados) {
        return Usuario.reconstituir(dados.id(), dados.login(), dados.senhaHash(), perfilDe(dados.perfil()),
                dados.pacienteId(), dados.medicoId(), dados.enfermeiroId());
    }
}
