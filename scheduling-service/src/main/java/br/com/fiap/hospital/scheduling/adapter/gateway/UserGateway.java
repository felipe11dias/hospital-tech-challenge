package br.com.fiap.hospital.scheduling.adapter.gateway;

import java.util.Objects;
import java.util.Optional;

import br.com.fiap.hospital.scheduling.adapter.datasource.IUserDataSource;
import br.com.fiap.hospital.scheduling.adapter.datasource.data.UserData;
import br.com.fiap.hospital.scheduling.application.gateway.IUserGateway;
import br.com.fiap.hospital.scheduling.domain.entity.user.Role;
import br.com.fiap.hospital.scheduling.domain.entity.user.User;
import br.com.fiap.hospital.scheduling.domain.exception.InvariantViolationException;

/**
 * Traduz o usuário gravado para o domínio: {@code ROLE_DOCTOR} vira {@link Role#DOCTOR}
 * (ADR-013; research R9). Um perfil fora do enum é dado corrompido, não credencial errada.
 */
public final class UserGateway implements IUserGateway {

    static final String PREFIX = "ROLE_";

    private final IUserDataSource source;

    private UserGateway(IUserDataSource source) {
        this.source = Objects.requireNonNull(source, "Origem de dados de usuário inválida");
    }

    public static UserGateway create(IUserDataSource source) {
        return new UserGateway(source);
    }

    @Override
    public Optional<User> findByLogin(String login) {
        return source.findByLogin(login).map(UserGateway::toDomain);
    }

    static Role roleOf(String storedName) {
        if (storedName == null || !storedName.startsWith(PREFIX)) {
            throw new IllegalStateException("Perfil gravado fora do padrão ROLE_*: " + storedName);
        }
        try {
            return Role.from(storedName.substring(PREFIX.length()));
        } catch (InvariantViolationException unknown) {
            throw new IllegalStateException("Perfil gravado desconhecido: " + storedName, unknown);
        }
    }

    private static User toDomain(UserData data) {
        return User.restore(data.id(), data.login(), data.passwordHash(), roleOf(data.role()),
                data.patientId(), data.doctorId(), data.nurseId(), data.createdAt(), data.lastUpdatedAt());
    }
}
