package co.edu.uco.asistenciasuco.application.features.sesionmanual.cancelarsesioncoordinador.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.sesionmanual.cancelarsesioncoordinador.primaryports.CancelarSesionCoordinadorInputPort.Comando;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.NotificacionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeEvent;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionCancelacionRepositoryPort.SesionCancelada;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionManualRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionManualRepositoryPort.DestinatarioSesionManual;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionProcedenciaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.SesionProcedenciaRepositoryProjection;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * DEUDA-001 P3 (TD-083): el toast global llega por el canal SSE del usuario, que solo entrega eventos que nombran al usuario como
 * destinatario. {@code SESION_CANCELADA} que cancela el coordinador debe nombrar a los estudiantes afectados (los que ya reciben
 * el correo), igual que ya lo hace la cancelacion del docente.
 */
class CancelarSesionCoordinadorEventoDuenoTest {

    private static final UUID SESION = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID GRUPO = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID COORDINADOR = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID ESTUDIANTE_1 = UUID.fromString("55555555-5555-5555-5555-555555555551");
    private static final UUID ESTUDIANTE_2 = UUID.fromString("55555555-5555-5555-5555-555555555552");
    private static final UUID DOCENTE = UUID.fromString("66666666-6666-6666-6666-666666666666");
    private static final LocalDateTime INICIO_UTC = LocalDateTime.of(2026, 11, 10, 13, 0);

    private final SesionProcedenciaQueryPort sesiones = mock(SesionProcedenciaQueryPort.class);
    private final SesionManualRepositoryPort repositorio = mock(SesionManualRepositoryPort.class);
    private final RealtimePublisherPort realtime = mock(RealtimePublisherPort.class);
    private final CancelarSesionCoordinadorUseCaseImpl useCase =
            new CancelarSesionCoordinadorUseCaseImpl(sesiones, repositorio, mock(NotificacionPort.class), realtime);

    @Test
    void el_evento_de_sesion_cancelada_nombra_a_los_estudiantes_afectados() {
        when(sesiones.consultarSesion(SESION)).thenReturn(Optional.of(new SesionProcedenciaRepositoryProjection(SESION, GRUPO, "Sesion extra",
                5, "COD5", 1, "01", "G01", INICIO_UTC, INICIO_UTC.plusHours(2), "UTC_V2", null)));
        when(repositorio.cancelarPorCoordinador(any(), any(), any(), any())).thenReturn(new SesionCancelada(SESION, GRUPO, INICIO_UTC, 2));
        when(repositorio.consultarDestinatariosSolicitud(SESION, COORDINADOR)).thenReturn(List.of(
                destinatario(DestinatarioSesionManual.TIPO_ESTUDIANTE, ESTUDIANTE_1),
                destinatario(DestinatarioSesionManual.TIPO_ESTUDIANTE, ESTUDIANTE_2),
                destinatario(DestinatarioSesionManual.TIPO_DOCENTE, DOCENTE),
                destinatario(DestinatarioSesionManual.TIPO_COORDINADOR, COORDINADOR)));

        useCase.execute(new Comando(SESION, "DUPLICADA", "Ya existe", COORDINADOR));

        final ArgumentCaptor<RealtimeEvent> evento = ArgumentCaptor.forClass(RealtimeEvent.class);
        verify(realtime).publish(evento.capture());
        assertTrue(evento.getValue().destinatariosUsuario().containsAll(List.of(ESTUDIANTE_1, ESTUDIANTE_2)),
                "SESION_CANCELADA debe nombrar a los estudiantes; destinatarios actuales: " + evento.getValue().destinatariosUsuario());
    }

    private static DestinatarioSesionManual destinatario(final String tipo, final UUID usuario) {
        return new DestinatarioSesionManual(tipo, usuario, "Nombre", "n@uco.edu.co", "Calculo", "G01", "Docente", INICIO_UTC,
                INICIO_UTC.plusHours(2));
    }
}
