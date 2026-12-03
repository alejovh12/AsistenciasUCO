package co.edu.uco.asistenciasuco.application.features.asistencia.resolversolicitudrevisionasistencia.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.alertainasistencia.common.EvaluadorAlertasInasistencia;
import co.edu.uco.asistenciasuco.application.features.asistencia.resolversolicitudrevisionasistencia.usecase.domain.ResolverSolicitudRevisionAsistenciaDomain;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.DestinatariosReclamoPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.DestinatarioReclamoProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.NotificacionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeEvent;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.AsistenciaRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** H-39: resolver un reclamo publica {@code RECLAMO_ASISTENCIA_RESUELTO} al estudiante y al docente titular (solo ids, mejor esfuerzo). */
class ResolverSolicitudRevisionAsistenciaEventoTest {

    private static final UUID SOLICITUD = UUID.randomUUID();
    private static final UUID USUARIO = UUID.randomUUID();
    private static final UUID GRUPO = UUID.randomUUID();
    private static final UUID USUARIO_ESTUDIANTE = UUID.randomUUID();
    private static final UUID USUARIO_DOCENTE = UUID.randomUUID();

    private final AsistenciaRepositoryPort repository = mock(AsistenciaRepositoryPort.class);
    private final InstitutionalScopePort scope = mock(InstitutionalScopePort.class);
    private final NotificacionPort notificacionPort = mock(NotificacionPort.class);
    private final DestinatariosReclamoPort destinatariosPort = mock(DestinatariosReclamoPort.class);
    private final RealtimePublisherPort realtime = mock(RealtimePublisherPort.class);
    private final ResolverSolicitudRevisionAsistenciaUseCaseImpl useCase = new ResolverSolicitudRevisionAsistenciaUseCaseImpl(
            repository, scope, notificacionPort, destinatariosPort, EvaluadorAlertasInasistencia.NINGUNO, realtime);

    private static DestinatarioReclamoProjection destinatario(final String rol, final UUID usuario, final UUID grupo) {
        return new DestinatarioReclamoProjection(rol, usuario, "Nombre " + rol, rol.toLowerCase() + "@uco.edu.co", grupo, "G01", "2026-08-24");
    }

    private static ResolverSolicitudRevisionAsistenciaDomain resolucion(final String accion) {
        return new ResolverSolicitudRevisionAsistenciaDomain(SOLICITUD, accion, "Observacion", USUARIO);
    }

    @Test
    void publica_el_evento_al_estudiante_y_al_docente_con_solo_ids() {
        when(scope.findDocenteIdByUsuario(USUARIO)).thenReturn(Optional.of(UUID.randomUUID()));
        when(destinatariosPort.consultarDestinatariosPorSolicitud(SOLICITUD)).thenReturn(List.of(
                destinatario("ESTUDIANTE", USUARIO_ESTUDIANTE, GRUPO), destinatario("DOCENTE", USUARIO_DOCENTE, GRUPO)));

        useCase.execute(resolucion("RECHAZADA"));

        final ArgumentCaptor<RealtimeEvent> evento = ArgumentCaptor.forClass(RealtimeEvent.class);
        verify(realtime).publish(evento.capture());
        assertEquals("RECLAMO_ASISTENCIA_RESUELTO", evento.getValue().type());
        assertEquals(Map.of("grupo", GRUPO.toString(), "reclamo", SOLICITUD.toString(), "decision", "RECHAZADA"), evento.getValue().payload());
        assertEquals(Set.of(USUARIO_ESTUDIANTE, USUARIO_DOCENTE), evento.getValue().destinatariosUsuario());
    }

    @Test
    void sin_destinatarios_estudiante_o_docente_o_sin_grupo_no_publica() {
        when(scope.findDocenteIdByUsuario(USUARIO)).thenReturn(Optional.of(UUID.randomUUID()));
        when(destinatariosPort.consultarDestinatariosPorSolicitud(SOLICITUD)).thenReturn(List.of());
        useCase.execute(resolucion("APROBADA"));
        when(destinatariosPort.consultarDestinatariosPorSolicitud(SOLICITUD)).thenReturn(List.of(destinatario("ESTUDIANTE", USUARIO_ESTUDIANTE, null)));
        useCase.execute(resolucion("APROBADA"));
        when(destinatariosPort.consultarDestinatariosPorSolicitud(SOLICITUD)).thenReturn(List.of(destinatario("COORDINADOR", UUID.randomUUID(), GRUPO)));
        useCase.execute(resolucion("APROBADA"));
        verifyNoInteractions(realtime);
    }

    @Test
    void un_fallo_del_evento_no_rompe_la_resolucion_ni_el_correo() {
        when(scope.findDocenteIdByUsuario(USUARIO)).thenReturn(Optional.of(UUID.randomUUID()));
        when(destinatariosPort.consultarDestinatariosPorSolicitud(SOLICITUD)).thenReturn(List.of(
                destinatario("ESTUDIANTE", USUARIO_ESTUDIANTE, GRUPO), destinatario("DOCENTE", USUARIO_DOCENTE, GRUPO)));
        doThrow(new IllegalStateException("sse")).when(realtime).publish(any());

        assertDoesNotThrow(() -> useCase.execute(resolucion("RECHAZADA")));
        verify(notificacionPort).notificar(any());
    }

    @Test
    void el_publicador_es_obligatorio() {
        assertThrows(NullPointerException.class, () -> new ResolverSolicitudRevisionAsistenciaUseCaseImpl(
                repository, scope, notificacionPort, destinatariosPort, EvaluadorAlertasInasistencia.NINGUNO, null));
    }
}
