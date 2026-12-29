package br.com.fiap.hospital.scheduling.application.usecase.appointment;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.UUID;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import br.com.fiap.hospital.scheduling.application.gateway.*;
import br.com.fiap.hospital.scheduling.domain.exception.AppointmentException;

class AppointmentUseCaseTest {
    private final Clock clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC);
    private final IAppointmentGateway store = mock(IAppointmentGateway.class);
    private final IAnnouncementGateway events = mock(IAnnouncementGateway.class);
    private final UUID actor = UUID.randomUUID();
    private final UUID doctor = UUID.randomUUID();

    @Test void eachWriteRegistersItsOwnSnapshotAndReadDoesNotWrite() {
        var first = ScheduleAppointmentUseCase.create(store, events, clock)
                .run(UUID.randomUUID(), doctor, Instant.MAX.minusSeconds(1), null, actor);
        when(store.find(first.id())).thenReturn(first);
        assertThat(FindAppointmentUseCase.create(store).run(first.id())).isSameAs(first);
        var next = RescheduleAppointmentUseCase.create(store, events, clock)
                .run(first.id(), 1, doctor, null);
        when(store.find(first.id())).thenReturn(next);
        when(store.doctorFor(actor)).thenReturn(doctor);
        var done = RecordEncounterUseCase.create(store, events, clock).run(first.id(), 2, actor, "Ok");
        var ordered = inOrder(store, events);
        for (var a : java.util.List.of(first, next, done)) {
            ordered.verify(store).save(a);
            ordered.verify(events).register(a);
        }
        verifyNoMoreInteractions(events);
    }

    @Test void staleCancellationHasNoSideEffects() {
        var appointment = ScheduleAppointmentUseCase.create(store, events, clock)
                .run(UUID.randomUUID(), doctor, Instant.ofEpochSecond(30), null, actor);
        when(store.find(appointment.id())).thenReturn(appointment);
        clearInvocations(store, events);
        var cancel = CancelAppointmentUseCase.create(store, events, clock);
        assertThatThrownBy(() -> cancel.run(appointment.id(), 9, actor, null)).isInstanceOf(AppointmentException.class);
        verify(store, never()).save(any());
        verifyNoInteractions(events);
    }
}
