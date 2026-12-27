package br.com.fiap.hospital.scheduling.infrastructure.persistence.jpa.user;

import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.com.fiap.hospital.scheduling.adapter.datasource.IUserDataSource;
import br.com.fiap.hospital.scheduling.adapter.datasource.data.UserData;

/**
 * Implementa {@link IUserDataSource} sobre o JPA: {@code UserJpaEntity} → {@code UserData},
 * com o perfil como está gravado ({@code ROLE_*}). Usuário sem perfil sai com perfil nulo, e o
 * domínio o recusa; mais de um perfil viola o índice da V1 e é tratado como dado corrompido.
 */
@Component
public class UserDataSourceJpa implements IUserDataSource {

    private final UserJpaRepository repository;

    public UserDataSourceJpa(UserJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserData> findByLogin(String login) {
        return repository.findByLoginWithRole(login).map(UserDataSourceJpa::toData);
    }

    private static UserData toData(UserJpaEntity user) {
        Set<RoleJpaEntity> roles = user.getRoles();
        if (roles.size() > 1) {
            throw new IllegalStateException("Usuário " + user.getId() + " com mais de um perfil gravado.");
        }
        String role = roles.stream().findFirst().map(RoleJpaEntity::getName).orElse(null);
        return new UserData(user.getId(), user.getLogin(), user.getPasswordHash(), role,
                user.getPatientId(), user.getDoctorId(), user.getNurseId(),
                user.getCreatedAt(), user.getLastUpdatedAt());
    }
}
