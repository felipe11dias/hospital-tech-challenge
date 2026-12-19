package br.com.fiap.hospital.agendamento.infrastructure.persistence.jpa.usuario;

import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.com.fiap.hospital.agendamento.adapter.datasource.IUsuarioDataSource;
import br.com.fiap.hospital.agendamento.adapter.datasource.data.UsuarioData;

/**
 * Implementa {@link IUsuarioDataSource} sobre o JPA: {@code UsuarioJpaEntity} → {@code UsuarioData},
 * com o perfil como está gravado ({@code ROLE_*}). Usuário sem perfil sai com perfil nulo, e o
 * domínio o recusa; mais de um perfil viola o índice da V1 e é tratado como dado corrompido.
 */
@Component
public class UsuarioDataSourceJpa implements IUsuarioDataSource {

    private final UsuarioJpaRepository repositorio;

    public UsuarioDataSourceJpa(UsuarioJpaRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UsuarioData> buscarPorLogin(String login) {
        return repositorio.findByLoginComPerfil(login).map(UsuarioDataSourceJpa::paraData);
    }

    private static UsuarioData paraData(UsuarioJpaEntity usuario) {
        Set<PerfilJpaEntity> perfis = usuario.getPerfis();
        if (perfis.size() > 1) {
            throw new IllegalStateException("Usuário " + usuario.getId() + " com mais de um perfil gravado.");
        }
        String perfil = perfis.stream().findFirst().map(PerfilJpaEntity::getNome).orElse(null);
        return new UsuarioData(usuario.getId(), usuario.getLogin(), usuario.getSenhaHash(), perfil,
                usuario.getPacienteId(), usuario.getMedicoId(), usuario.getEnfermeiroId());
    }
}
