package co.edu.uco.asistenciasuco.application.features.recesoacademico.crearreceso.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.recesoacademico.crearreceso.primaryports.CrearRecesoAcademicoInputPort.Comando;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.NotificacionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeEvent;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.RecesoAcademicoRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.RecesoAcademicoRepositoryPort.DestinatarioReceso;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.RecesoAcademicoRepositoryPort.RecesoCreado;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * DEUDA-001 P3 (TD-083): el evento {@code SESION_CANCELADA} del receso (uno por grupo) debe nombrar a los estudiantes de ESE grupo,
 * porque el canal SSE del usuario solo entrega eventos con el usuario como destinatario. Los de otro grupo no se nombran.
 */
class CrearRecesoEventoDuenoTest {

    private static final UUID PERIODO = UUID.randomUUID();
    private static final UUID ADMIN = UUID.randomUUID();
    private static final UUID RECESO = UUID.randomUUID();
    private static final UUID GRUPO_A = UUID.randomUUID();
    private static final UUID GRUPO_B = UUID.randomUUID();
    private static final UUID EST_A = UUID.randomUUID();
    private static final UUID EST_B = UUID.randomUUID();
    private static final LocalDate FECHA = LocalDate.of(2026, 12, 3);

    private final RecesoAcademicoRepositoryPort repositorio = mock(RecesoAcademicoRepositoryPort.class);
    private final RealtimePublisherPort realtime = mock(RealtimePublisherPort.class);
    private final CrearRecesoAcademicoUseCaseImpl useCase =
            new CrearRecesoAcademicoUseCaseImpl(repositorio, mock(NotificacionPort.class), realtime);

    @Test
    void cada_evento_por_grupo_nombra_a_los_estudiantes_de_ese_grupo() {
        when(repositorio.crear(any(), any(), any(), any(), any())).thenReturn(new RecesoCreado(RECESO, 2, 0, "ok"));
        when(repositorio.consultarDestinatarios(RECESO, ADMIN)).thenReturn(List.of(
                fila("ESTUDIANTE", EST_A, UUID.randomUUID(), GRUPO_A),
                fila("ESTUDIANTE", EST_B, UUID.randomUUID(), GRUPO_B)));

        useCase.execute(new Comando(PERIODO, FECHA, "Jornada institucional", ADMIN));

        final ArgumentCaptor<RealtimeEvent> eventos = ArgumentCaptor.forClass(RealtimeEvent.class);
        verify(realtime, times(2)).publish(eventos.capture());
        for (final RealtimeEvent evento : eventos.getAllValues()) {
            final boolean esDelGrupoA = GRUPO_A.toString().equals(evento.payload().get("grupo"));
            final UUID propio = esDelGrupoA ? EST_A : EST_B;
            final UUID ajeno = esDelGrupoA ? EST_B : EST_A;
            assertTrue(evento.destinatariosUsuario().contains(propio), "Debe nombrar al estudiante del grupo: " + evento.payload());
            assertFalse(evento.destinatariosUsuario().contains(ajeno), "No debe nombrar a estudiantes de otro grupo.");
        }
        assertEquals(2, eventos.getAllValues().size());
    }

    private static DestinatarioReceso fila(final String rol, final UUID usuario, final UUID sesion, final UUID grupo) {
        return new DestinatarioReceso(rol, usuario, "Nombre", "n@uco.edu.co", sesion, grupo, "Asignatura", "G01", FECHA,
                LocalDateTime.of(2026, 12, 3, 13, 0), LocalDateTime.of(2026, 12, 3, 15, 0), "Receso");
    }
}
