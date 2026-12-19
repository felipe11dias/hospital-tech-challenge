package br.com.fiap.hospital.agendamento.infrastructure.persistence.jpa.usuario;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Leitura do usuário por login, com o perfil na mesma consulta (sem N+1). */
public interface UsuarioJpaRepository extends JpaRepository<UsuarioJpaEntity, UUID> {

    @Query("select u from UsuarioJpaEntity u left join fetch u.perfis where u.login = :login")
    Optional<UsuarioJpaEntity> findByLoginComPerfil(@Param("login") String login);
}
