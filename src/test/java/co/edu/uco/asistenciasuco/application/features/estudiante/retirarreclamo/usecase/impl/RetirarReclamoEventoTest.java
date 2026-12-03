package co.edu.uco.asistenciasuco.application.features.estudiante.retirarreclamo.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.estudiante.retirarreclamo.usecase.domain.RetirarReclamoDomain;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.DestinatariosReclamoPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.DestinatarioReclamoProjection;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** H-39: retirar un reclamo publica {@code RECLAMO_ASISTENCIA_RETIRADO} al estudiante y al docente titular, solo tras el SP exitoso. */
class RetirarReclamoEventoTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID RECLAMO = UUID.randomUUID();
    private static final UUID GRUPO = UUID.randomUUID();
    private static final UUID USUARIO_ESTUDIANTE = UUID.randomUUID();
    private static final UUID USUARIO_DOCENTE = UUID.randomUUID();

    private final InstitutionalScopePort scope = mock(InstitutionalScopePort.class);
    private final AsistenciaRepositoryPort asistencias = mock(AsistenciaRepositoryPort.class);
    private final DestinatariosReclamoPort destinatariosPort = mock(DestinatariosReclamoPort.class);
    private final RealtimePublisherPort realtime = mock(RealtimePublisherPort.class);
    private final RetirarReclamoUseCaseImpl useCase = new RetirarReclamoUseCaseImpl(scope, asistencias, destinatariosPort, realtime);

    private static DestinatarioReclamoProjection destinatario(final String rol, final UUID usuario, final UUID grupo) {
        return new DestinatarioReclamoProjection(rol, usuario, "Nombre " + rol, null, grupo, "G01", "2026-08-24");
    }

    @Test
    void publica_el_evento_al_estudiante_y_al_docente_tras_retirar() {
        when(scope.findEstudianteIdByUsuario(ACTOR)).thenReturn(Optional.of(UUID.randomUUID()));
        when(asistencias.retirarSolicitudRevision(RECLAMO, ACTOR)).thenReturn("Retirada.");
        when(destinatariosPort.consultarDestinatariosPorSolicitud(RECLAMO)).thenReturn(List.of(
                destinatario("ESTUDIANTE", USUARIO_ESTUDIANTE, GRUPO), destinatario("DOCENTE", USUARIO_DOCENTE, GRUPO)));

        assertEquals("Retirada.", useCase.execute(new RetirarReclamoDomain(RECLAMO, ACTOR)));

        final ArgumentCaptor<RealtimeEvent> evento = ArgumentCaptor.forClass(RealtimeEvent.class);
        verify(realtime).publish(evento.capture());
        assertEquals("RECLAMO_ASISTENCIA_RETIRADO", evento.getValue().type());
        assertEquals(Map.of("grupo", GRUPO.toString(), "reclamo", RECLAMO.toString()), evento.getValue().payload());
        assertEquals(Set.of(USUARIO_ESTUDIANTE, USUARIO_DOCENTE), evento.getValue().destinatariosUsuario());
    }

    @Test
    void si_el_sp_rechaza_no_consulta_ni_publica() {
        when(scope.findEstudianteIdByUsuario(ACTOR)).thenReturn(Optional.of(UUID.randomUUID()));
        when(asistencias.retirarSolicitudRevision(RECLAMO, ACTOR)).thenThrow(new IllegalStateException("REV_007"));

        final var domain = new RetirarReclamoDomain(RECLAMO, ACTOR);
        assertThrows(IllegalStateException.class, () -> useCase.execute(domain));
        verifyNoInteractions(destinatariosPort, realtime);
    }

    @Test
    void los_fallos_de_la_consulta_o_del_evento_no_cambian_la_respuesta_y_sin_grupo_no_publica() {
        when(scope.findEstudianteIdByUsuario(ACTOR)).thenReturn(Optional.of(UUID.randomUUID()));
        when(asistencias.retirarSolicitudRevision(RECLAMO, ACTOR)).thenReturn("Retirada.");
        final var domain = new RetirarReclamoDomain(RECLAMO, ACTOR);

        when(destinatariosPort.consultarDestinatariosPorSolicitud(RECLAMO)).thenThrow(new IllegalStateException("db"));
        assertEquals("Retirada.", useCase.execute(domain));
        doReturn(List.of()).when(destinatariosPort).consultarDestinatariosPorSolicitud(RECLAMO);
        assertEquals("Retirada.", useCase.execute(domain));
        doReturn(List.of(destinatario("ESTUDIANTE", USUARIO_ESTUDIANTE, null))).when(destinatariosPort).consultarDestinatariosPorSolicitud(RECLAMO);
        assertEquals("Retirada.", useCase.execute(domain));
        verifyNoInteractions(realtime);

        doReturn(List.of(destinatario("ESTUDIANTE", USUARIO_ESTUDIANTE, GRUPO))).when(destinatariosPort).consultarDestinatariosPorSolicitud(RECLAMO);
        doThrow(new IllegalStateException("sse")).when(realtime).publish(any());
        assertEquals("Retirada.", useCase.execute(domain));
    }

    @Test
    void las_dependencias_nuevas_son_obligatorias() {
        assertThrows(NullPointerException.class, () -> new RetirarReclamoUseCaseImpl(scope, asistencias, null, realtime));
        assertThrows(NullPointerException.class, () -> new RetirarReclamoUseCaseImpl(scope, asistencias, destinatariosPort, null));
    }
}
