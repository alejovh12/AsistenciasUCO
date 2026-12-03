package co.edu.uco.asistenciasuco.application.features.asistencia.solicitarrevisionasistencia.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.asistencia.solicitarrevisionasistencia.usecase.domain.SolicitarRevisionAsistenciaDomain;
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

/** H-39: radicar un reclamo publica {@code RECLAMO_ASISTENCIA_RADICADO} al estudiante y al docente titular (solo ids, mejor esfuerzo). */
class SolicitarRevisionAsistenciaEventoTest {

    private static final UUID SESION = UUID.randomUUID();
    private static final UUID USUARIO = UUID.randomUUID();
    private static final UUID ESTUDIANTE = UUID.randomUUID();
    private static final UUID GRUPO = UUID.randomUUID();
    private static final UUID USUARIO_ESTUDIANTE = UUID.randomUUID();
    private static final UUID USUARIO_DOCENTE = UUID.randomUUID();

    private final AsistenciaRepositoryPort repository = mock(AsistenciaRepositoryPort.class);
    private final InstitutionalScopePort scope = mock(InstitutionalScopePort.class);
    private final NotificacionPort notificacionPort = mock(NotificacionPort.class);
    private final DestinatariosReclamoPort destinatariosPort = mock(DestinatariosReclamoPort.class);
    private final RealtimePublisherPort realtime = mock(RealtimePublisherPort.class);
    private final SolicitarRevisionAsistenciaUseCaseImpl useCase =
            new SolicitarRevisionAsistenciaUseCaseImpl(repository, scope, notificacionPort, destinatariosPort, realtime);

    private static SolicitarRevisionAsistenciaDomain domain() {
        return new SolicitarRevisionAsistenciaDomain(SESION, "MED", "Incapacidad medica", List.of(), USUARIO);
    }

    private static DestinatarioReclamoProjection destinatario(final String rol, final UUID usuario, final UUID grupo) {
        return new DestinatarioReclamoProjection(rol, usuario, "Nombre " + rol, rol.toLowerCase() + "@uco.edu.co", grupo, "G01", "2026-08-24");
    }

    @Test
    void publica_el_evento_al_estudiante_y_al_docente_con_solo_ids() {
        when(scope.findEstudianteIdByUsuario(USUARIO)).thenReturn(Optional.of(ESTUDIANTE));
        when(destinatariosPort.consultarDestinatariosPorSesion(SESION, ESTUDIANTE)).thenReturn(List.of(
                destinatario("ESTUDIANTE", USUARIO_ESTUDIANTE, GRUPO), destinatario("DOCENTE", USUARIO_DOCENTE, GRUPO)));

        useCase.execute(domain());

        final ArgumentCaptor<RealtimeEvent> evento = ArgumentCaptor.forClass(RealtimeEvent.class);
        verify(realtime).publish(evento.capture());
        assertEquals("RECLAMO_ASISTENCIA_RADICADO", evento.getValue().type());
        assertEquals(Map.of("grupo", GRUPO.toString(), "sesion", SESION.toString()), evento.getValue().payload());
        assertEquals(Set.of(USUARIO_ESTUDIANTE, USUARIO_DOCENTE), evento.getValue().destinatariosUsuario());
    }

    @Test
    void sin_destinatarios_o_sin_grupo_no_publica() {
        when(scope.findEstudianteIdByUsuario(USUARIO)).thenReturn(Optional.of(ESTUDIANTE));
        when(destinatariosPort.consultarDestinatariosPorSesion(SESION, ESTUDIANTE)).thenReturn(List.of());
        useCase.execute(domain());
        when(destinatariosPort.consultarDestinatariosPorSesion(SESION, ESTUDIANTE)).thenReturn(List.of(
                destinatario("ESTUDIANTE", USUARIO_ESTUDIANTE, null), destinatario("COORDINADOR", UUID.randomUUID(), null)));
        useCase.execute(domain());
        when(destinatariosPort.consultarDestinatariosPorSesion(SESION, ESTUDIANTE)).thenReturn(List.of(
                destinatario("COORDINADOR", UUID.randomUUID(), GRUPO)));
        useCase.execute(domain());
        verifyNoInteractions(realtime);
    }

    @Test
    void un_fallo_del_evento_no_rompe_la_radicacion_ni_el_correo() {
        when(scope.findEstudianteIdByUsuario(USUARIO)).thenReturn(Optional.of(ESTUDIANTE));
        when(destinatariosPort.consultarDestinatariosPorSesion(SESION, ESTUDIANTE)).thenReturn(List.of(
                destinatario("ESTUDIANTE", USUARIO_ESTUDIANTE, GRUPO), destinatario("DOCENTE", USUARIO_DOCENTE, GRUPO)));
        doThrow(new IllegalStateException("sse")).when(realtime).publish(any());

        assertDoesNotThrow(() -> useCase.execute(domain()));
        verify(notificacionPort).notificar(any());
    }

    @Test
    void el_fallo_de_la_consulta_de_destinatarios_no_publica() {
        when(scope.findEstudianteIdByUsuario(USUARIO)).thenReturn(Optional.of(ESTUDIANTE));
        when(destinatariosPort.consultarDestinatariosPorSesion(SESION, ESTUDIANTE)).thenThrow(new IllegalStateException("db"));

        assertDoesNotThrow(() -> useCase.execute(domain()));
        verifyNoInteractions(realtime);
    }

    @Test
    void el_publicador_es_obligatorio() {
        assertThrows(NullPointerException.class,
                () -> new SolicitarRevisionAsistenciaUseCaseImpl(repository, scope, notificacionPort, destinatariosPort, null));
    }
}
