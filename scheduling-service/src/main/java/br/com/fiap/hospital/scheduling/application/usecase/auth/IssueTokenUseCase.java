package br.com.fiap.hospital.scheduling.application.usecase.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import br.com.fiap.hospital.scheduling.application.dto.IssuedTokenDTO;
import br.com.fiap.hospital.scheduling.application.gateway.ITokenGateway;
import br.com.fiap.hospital.scheduling.application.gateway.IUserGateway;
import br.com.fiap.hospital.scheduling.domain.entity.user.User;

/**
 * Emite o token de quem já se autenticou, válido por 1 hora (ADR-007; F1 FR-003, CA1; research R4).
 *
 * <p>Antes de emitir, confere que o cadastro vinculado é do tipo do perfil (FR-013; research R5): o
 * PATIENT sem cadastro de paciente, ou o DOCTOR ligado a um paciente, não recebe token, porque o
 * token declararia uma identidade que o dado não sustenta.
 *
 * <p>O relógio entra por {@link Clock}, para o teste fixar o instante. Os instantes vão truncados
 * ao segundo, a precisão do JWT: o {@code expiresAt} da resposta é o mesmo do claim {@code exp}.
 */
public final class IssueTokenUseCase {

    static final Duration VALIDITY = Duration.ofHours(1);

    private final IUserGateway users;
    private final ITokenGateway tokens;
    private final Clock clock;

    private IssueTokenUseCase(IUserGateway users, ITokenGateway tokens, Clock clock) {
        this.users = Objects.requireNonNull(users, "Gateway de usuários inválido");
        this.tokens = Objects.requireNonNull(tokens, "Gateway de token inválido");
        this.clock = Objects.requireNonNull(clock, "Relógio inválido");
    }

    public static IssueTokenUseCase create(IUserGateway users, ITokenGateway tokens, Clock clock) {
        return new IssueTokenUseCase(users, tokens, clock);
    }

    /**
     * @throws IllegalStateException se o login não existir: a emissão só acontece depois da
     *         autenticação, então a ausência é um estado inconsistente, não uma credencial errada
     * @throws br.com.fiap.hospital.scheduling.domain.exception.InconsistentDataException se o
     *         cadastro vinculado não for do tipo do perfil
     */
    public IssuedTokenDTO run(String login) {
        User user = users.findByLogin(login)
                .orElseThrow(() -> new IllegalStateException("Usuário autenticado não encontrado: " + login));
        user.checkPersonMatchesRole();
        Instant issuedAt = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plus(VALIDITY);
        return new IssuedTokenDTO(tokens.issue(user, issuedAt, expiresAt), expiresAt);
    }
}
