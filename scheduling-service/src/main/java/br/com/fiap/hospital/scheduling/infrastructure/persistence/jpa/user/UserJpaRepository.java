package br.com.fiap.hospital.scheduling.infrastructure.persistence.jpa.user;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Leitura do usuário por login, com o perfil na mesma consulta (sem N+1). */
public interface UserJpaRepository extends JpaRepository<UserJpaEntity, UUID> {

    @Query("select u from UserJpaEntity u left join fetch u.roles where u.login = :login")
    Optional<UserJpaEntity> findByLoginWithRole(@Param("login") String login);
}
