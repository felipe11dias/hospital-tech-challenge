package br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring.appointment;

import java.net.URI;
import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import br.com.fiap.hospital.scheduling.adapter.controller.AppointmentController;
import br.com.fiap.hospital.scheduling.adapter.presenter.view.AppointmentView;
import br.com.fiap.hospital.scheduling.domain.exception.AppointmentException;
import br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring.security.Permissions;
import static br.com.fiap.hospital.scheduling.domain.exception.AppointmentException.Kind.*;

@RestController
@RequestMapping("/api/v1/appointments")
public class AppointmentRestController {
    private final AppointmentController appointments;

    public AppointmentRestController(AppointmentController appointments) {
        this.appointments = appointments;
    }

    public record Schedule(UUID patientId, UUID doctorId, Instant scheduledAt, @JsonAlias("motivo") String reason) {}
    public record Reschedule(UUID doctorId, Instant scheduledAt) {}
    public record Cancellation(@JsonAlias("reason") String cancellationReason) {}
    public record ClinicalRecord(String notes) {}

    @PostMapping
    @PreAuthorize(Permissions.SCHEDULE_APPOINTMENT)
    @Operation(summary = "Agendar consulta")
    @ApiResponse(responseCode = "201", description = "Consulta criada com Location e ETag")
    public ResponseEntity<AppointmentView> schedule(@RequestBody Schedule body, @AuthenticationPrincipal Jwt jwt) {
        var result = appointments.schedule(body.patientId(), body.doctorId(), body.scheduledAt(),
                body.reason(), author(jwt));
        return ResponseEntity.created(URI.create("/api/v1/appointments/" + result.id()))
                .eTag(tag(result)).body(result);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permissions.READ_APPOINTMENT)
    @Operation(summary = "Consultar agendamento e versão")
    public ResponseEntity<AppointmentView> find(@PathVariable UUID id) {
        return ok(appointments.find(id));
    }

    @PatchMapping("/{id}")
    @PreAuthorize(Permissions.RESCHEDULE_APPOINTMENT)
    @Operation(summary = "Alterar horário ou médico", description = "Envie o ETag em If-Match. Ausente: 428. Desatualizado: 412.")
    public ResponseEntity<AppointmentView> reschedule(@PathVariable UUID id,
            @RequestHeader(value = "If-Match", required = false) String tag, @RequestBody Reschedule body) {
        return ok(appointments.reschedule(id, version(tag), body.doctorId(), body.scheduledAt()));
    }

    @PostMapping("/{id}/cancellation")
    @PreAuthorize(Permissions.CANCEL_APPOINTMENT)
    @Operation(summary = "Cancelar consulta", description = "Envie o ETag em If-Match e um objeto JSON com motivo opcional.")
    public ResponseEntity<AppointmentView> cancel(@PathVariable UUID id,
            @RequestHeader(value = "If-Match", required = false) String tag,
            @RequestBody Cancellation body, @AuthenticationPrincipal Jwt jwt) {
        return ok(appointments.cancel(id, version(tag), author(jwt), body.cancellationReason()));
    }

    @PostMapping("/{id}/encounter")
    @PreAuthorize(Permissions.RECORD_ENCOUNTER)
    @Operation(summary = "Registrar atendimento", description = "Exclusivo do médico. Envie o ETag em If-Match.")
    public ResponseEntity<AppointmentView> record(@PathVariable UUID id,
            @RequestHeader(value = "If-Match", required = false) String tag,
            @RequestBody ClinicalRecord body, @AuthenticationPrincipal Jwt jwt) {
        return ok(appointments.recordEncounter(id, version(tag), author(jwt), body.notes()));
    }

    // Compatibilidade com os dois exemplos de rota anteriores à padronização do ADR-018.
    @Hidden
    @PostMapping("/{id}/cancelamento")
    @PreAuthorize(Permissions.CANCEL_APPOINTMENT)
    public ResponseEntity<AppointmentView> cancelLegacy(@PathVariable UUID id,
            @RequestHeader(value = "If-Match", required = false) String tag,
            @RequestBody Cancellation body, @AuthenticationPrincipal Jwt jwt) {
        return cancel(id, tag, body, jwt);
    }

    @Hidden
    @PostMapping("/{id}/atendimento")
    @PreAuthorize(Permissions.RECORD_ENCOUNTER)
    public ResponseEntity<AppointmentView> recordLegacy(@PathVariable UUID id,
            @RequestHeader(value = "If-Match", required = false) String tag,
            @RequestBody ClinicalRecord body, @AuthenticationPrincipal Jwt jwt) {
        return record(id, tag, body, jwt);
    }

    private static UUID author(Jwt jwt) {
        return UUID.fromString(jwt.getClaimAsString("uid"));
    }

    private static int version(String tag) {
        if (tag == null) {
            throw new AppointmentException(REQUIRED, "Envie o ETag da consulta em If-Match.");
        }
        if (tag.matches("\"[1-9][0-9]{0,9}\"")) {
            long value = Long.parseLong(tag.substring(1, tag.length() - 1));
            if (value <= Integer.MAX_VALUE) {
                return (int) value;
            }
        }
        throw new AppointmentException(INVALID, "If-Match deve conter a versão entre aspas.");
    }

    private static String tag(AppointmentView view) {
        return "\"" + view.version() + "\"";
    }

    private static ResponseEntity<AppointmentView> ok(AppointmentView view) {
        return ResponseEntity.ok().eTag(tag(view)).body(view);
    }
}
