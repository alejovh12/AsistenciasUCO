package co.edu.uco.asistenciasuco.application.features.docente.retirarestudiantegrupo.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.docente.retirarestudiantegrupo.usecase.domain.RetirarEstudianteGrupoDomain;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.RetiroEstudianteGrupoPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.DestinatarioRetiroProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.NotificacionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeEvent;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** H-39: retirar a un estudiante publica {@code ESTUDIANTE_RETIRADO} al estudiante y al docente titular (no al coordinador), solo ids. */
class RetirarEstudianteGrupoEventoTest {

    private static final UUID USUARIO = UUID.randomUUID();
    private static final UUID GRUPO = UUID.randomUUID();
    private static final UUID ESTUDIANTE = UUID.randomUUID();
    private static final UUID USUARIO_ESTUDIANTE = UUID.randomUUID();
    private static final UUID USUARIO_DOCENTE = UUID.randomUUID();
    private static final UUID USUARIO_COORDINADOR = UUID.randomUUID();

    private final InstitutionalScopePort scopePort = mock(InstitutionalScopePort.class);
    private final RetiroEstudianteGrupoPort retiroPort = mock(RetiroEstudianteGrupoPort.class);
    private final NotificacionPort notificacionPort = mock(NotificacionPort.class);
    private final RealtimePublisherPort realtime = mock(RealtimePublisherPort.class);
    private final RetirarEstudianteGrupoUseCaseImpl useCase =
            new RetirarEstudianteGrupoUseCaseImpl(scopePort, retiroPort, notificacionPort, realtime);

    private static DestinatarioRetiroProjection destinatario(final String rol, final UUID usuario) {
        return new DestinatarioRetiroProjection(rol, usuario, "Nombre " + rol, rol + "@uco.edu.co", GRUPO, 1, "Grupo 1", "Calculo");
    }

    private static RetirarEstudianteGrupoDomain domain() {
        return RetirarEstudianteGrupoDomain.of(USUARIO, GRUPO, ESTUDIANTE, "Inasistencia reiterada");
    }

    @Test
    void publica_el_evento_al_estudiante_y_al_docente_sin_el_coordinador() {
        when(scopePort.findDocenteIdByUsuario(USUARIO)).thenReturn(Optional.of(UUID.randomUUID()));
        when(retiroPort.consultarDestinatarios(GRUPO, ESTUDIANTE, USUARIO)).thenReturn(List.of(
                destinatario("ESTUDIANTE", USUARIO_ESTUDIANTE), destinatario("DOCENTE", USUARIO_DOCENTE),
                destinatario("COORDINADOR", USUARIO_COORDINADOR)));

        useCase.execute(domain());

        final ArgumentCaptor<RealtimeEvent> evento = ArgumentCaptor.forClass(RealtimeEvent.class);
        verify(realtime).publish(evento.capture());
        assertEquals("ESTUDIANTE_RETIRADO", evento.getValue().type());
        assertEquals(Map.of("grupo", GRUPO.toString(), "estudiante", ESTUDIANTE.toString()), evento.getValue().payload());
        assertEquals(Set.of(USUARIO_ESTUDIANTE, USUARIO_DOCENTE), evento.getValue().destinatariosUsuario());
    }

    @Test
    void sin_destinatarios_no_publica_y_el_fallo_del_evento_no_rompe_el_retiro() {
        when(scopePort.findDocenteIdByUsuario(USUARIO)).thenReturn(Optional.of(UUID.randomUUID()));
        when(retiroPort.consultarDestinatarios(GRUPO, ESTUDIANTE, USUARIO)).thenReturn(List.of());
        useCase.execute(domain());
        when(retiroPort.consultarDestinatarios(GRUPO, ESTUDIANTE, USUARIO)).thenReturn(List.of(destinatario("COORDINADOR", USUARIO_COORDINADOR)));
        useCase.execute(domain());
        when(retiroPort.consultarDestinatarios(GRUPO, ESTUDIANTE, USUARIO)).thenThrow(new IllegalStateException("db"));
        useCase.execute(domain());
        verifyNoInteractions(realtime);

        doReturn(List.of(destinatario("ESTUDIANTE", USUARIO_ESTUDIANTE))).when(retiroPort).consultarDestinatarios(GRUPO, ESTUDIANTE, USUARIO);
        doThrow(new IllegalStateException("sse")).when(realtime).publish(any());
        assertDoesNotThrow(() -> useCase.execute(domain()));
        verify(notificacionPort, atLeastOnce()).notificar(any());
    }

    @Test
    void el_publicador_es_obligatorio() {
        assertThrows(NullPointerException.class, () -> new RetirarEstudianteGrupoUseCaseImpl(scopePort, retiroPort, notificacionPort, null));
    }
}
