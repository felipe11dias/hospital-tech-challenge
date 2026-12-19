package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.fiap.hospital.agendamento.adapter.controller.AuthController;
import br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.security.SecurityConfig;

/**
 * {@code POST /api/v1/auth/token}: troca usuário e senha, já conferidos pela cadeia Basic, por um
 * token de 1 hora (F1 FR-003; contracts/auth-token.openapi.yaml). A falha de credencial nunca
 * chega aqui: a cadeia responde antes, com a resposta única de FR-009.
 */
@RestController
@Tag(name = "Autenticação")
public class AuthRestController {

    private final AuthController auth;

    public AuthRestController(AuthController auth) {
        this.auth = auth;
    }

    @PostMapping(SecurityConfig.ROTA_DO_TOKEN)
    @Operation(summary = "Obter o token de acesso", security = @SecurityRequirement(name = "basic"))
    public ResponseEntity<TokenResponse> emitir(Authentication autenticado) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(TokenResponse.de(auth.emitir(autenticado.getName())));
    }
}
