package co.edu.uco.asistenciasuco.application.features.alertainasistencia;

import co.edu.uco.asistenciasuco.application.features.alertainasistencia.common.AvisoAlertasInasistenciaService;
import co.edu.uco.asistenciasuco.application.features.alertainasistencia.common.NovedadAlerta;
import co.edu.uco.asistenciasuco.application.features.alertainasistencia.common.Persona;
import co.edu.uco.asistenciasuco.application.features.alertainasistencia.common.ResultadoEvaluacion;
import co.edu.uco.asistenciasuco.application.features.alertainasistencia.common.RevisionPendienteDocente;
import co.edu.uco.asistenciasuco.application.features.revisioncancelacion.common.DestinatarioRevision;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.Notificacion;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.NotificacionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeEvent;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.AlertaInasistenciaRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.RevisionCancelacionRepositoryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * E2E H-19: la reapertura de una revision rechazada (misma fila, vuelve a PENDIENTE_DOCENTE) no trae novedad en {@code novedadesJSON}; el
 * aviso al docente sale del conteo {@code revisionesCreadas} del SP y de las revisiones pendientes mas recientes del grupo, con el mismo
 * correo y el mismo evento que una revision nueva.
 */
class AvisoReaperturaRevisionTest {

    private static final UUID GRUPO = UUID.randomUUID();
    private static final UUID EG = UUID.randomUUID();
    private static final UUID USUARIO_DOC = UUID.randomUUID();
    private static final UUID REVISION = UUID.randomUUID();

    private AlertaInasistenciaRepositoryPort repositorio;
    private RevisionCancelacionRepositoryPort revisiones;
    private NotificacionPort notificaciones;
    private RealtimePublisherPort realtime;
    private AvisoAlertasInasistenciaService servicio;

    @BeforeEach
    void preparar() {
        repositorio = mock(AlertaInasistenciaRepositoryPort.class);
        revisiones = mock(RevisionCancelacionRepositoryPort.class);
        notificaciones = mock(NotificacionPort.class);
        realtime = mock(RealtimePublisherPort.class);
        servicio = new AvisoAlertasInasistenciaService(repositorio, revisiones, notificaciones, realtime);
    }

    private static ResultadoEvaluacion sinNovedades(final int revisionesCreadas) {
        return new ResultadoEvaluacion(0, 0, 0, revisionesCreadas, List.of());
    }

    private static DestinatarioRevision docente() {
        return new DestinatarioRevision("DOCENTE", "DOCENTE", USUARIO_DOC, "Doc Uno", "doc@x.co", null, false, GRUPO, 1, "G01",
                "Bases de datos", "Est Uno", "Doc Uno", "PENDIENTE_DOCENTE", new BigDecimal("24.00"), new BigDecimal("20.00"),
                null, null, null);
    }

    private static DestinatarioRevision estudiante() {
        return new DestinatarioRevision("ESTUDIANTE", "ESTUDIANTE", UUID.randomUUID(), "Est Uno", "est@x.co", null, false, GRUPO, 1,
                "G01", "Bases de datos", "Est Uno", "Doc Uno", "PENDIENTE_DOCENTE", new BigDecimal("24.00"), new BigDecimal("20.00"),
                null, null, null);
    }

    @Test
    void una_reapertura_avisa_al_docente_con_el_mismo_correo_y_evento_que_una_revision_nueva() {
        when(repositorio.evaluar(GRUPO, null)).thenReturn(sinNovedades(1));
        when(repositorio.consultarRevisionesPendientesDocente(GRUPO, null, 1))
                .thenReturn(List.of(new RevisionPendienteDocente(REVISION, USUARIO_DOC, EG, GRUPO)));
        when(revisiones.consultarDestinatarios(USUARIO_DOC, REVISION)).thenReturn(List.of(estudiante(), docente()));

        servicio.evaluarYAvisar(GRUPO, null);

        final ArgumentCaptor<Notificacion> aviso = ArgumentCaptor.forClass(Notificacion.class);
        verify(notificaciones).notificar(aviso.capture());
        assertEquals(Notificacion.TIPO_REVISION_CANCELACION_PENDIENTE, aviso.getValue().tipo());
        assertEquals(USUARIO_DOC, aviso.getValue().destinatarios().getFirst().idUsuario());
        assertEquals("doc@x.co", aviso.getValue().destinatarios().getFirst().correo());
        assertEquals(REVISION.toString(), aviso.getValue().datos().get("idRevision"));
        assertEquals("24.00", aviso.getValue().datos().get("porcentaje"));
        assertEquals("20.00", aviso.getValue().datos().get("limite"));
        assertEquals("Est Uno", aviso.getValue().datos().get("estudiante"));
        assertEquals("G01 de Bases de datos", aviso.getValue().datos().get("grupo"));
        final ArgumentCaptor<RealtimeEvent> evento = ArgumentCaptor.forClass(RealtimeEvent.class);
        verify(realtime).publish(evento.capture());
        assertEquals("REVISION_CANCELACION_CREADA", evento.getValue().type());
        assertEquals(Set.of(USUARIO_DOC), evento.getValue().destinatariosUsuario());
        assertEquals(REVISION.toString(), evento.getValue().payload().get("revision"));
        assertEquals(EG.toString(), evento.getValue().payload().get("estudianteGrupo"));
        assertEquals(GRUPO.toString(), evento.getValue().payload().get("grupo"));
        assertEquals("PENDIENTE_DOCENTE", evento.getValue().payload().get("estado"));
    }

    @Test
    void la_evaluacion_de_una_matricula_acota_la_busqueda_a_esa_matricula() {
        when(repositorio.evaluar(GRUPO, EG)).thenReturn(sinNovedades(1));
        when(repositorio.consultarRevisionesPendientesDocente(GRUPO, EG, 1))
                .thenReturn(List.of(new RevisionPendienteDocente(REVISION, USUARIO_DOC, EG, GRUPO)));
        when(revisiones.consultarDestinatarios(USUARIO_DOC, REVISION)).thenReturn(List.of(docente()));

        servicio.evaluarYAvisar(GRUPO, EG);

        verify(notificaciones).notificar(any());
        verify(realtime).publish(any());
    }

    @Test
    void sin_reaperturas_no_consulta_revisiones_pendientes() {
        when(repositorio.evaluar(GRUPO, null)).thenReturn(sinNovedades(0));

        servicio.evaluarYAvisar(GRUPO, null);

        verify(repositorio, never()).consultarRevisionesPendientesDocente(any(), any(), org.mockito.ArgumentMatchers.anyInt());
        verifyNoInteractions(notificaciones, realtime, revisiones);
    }

    @Test
    void una_revision_creada_con_novedad_no_se_avisa_dos_veces() {
        final UUID creada = UUID.randomUUID();
        final NovedadAlerta novedad = new NovedadAlerta(UUID.randomUUID(), "PERDIDA", 2, true, new BigDecimal("21.50"), new BigDecimal("20.00"),
                new BigDecimal("20.00"), new BigDecimal("5"), new BigDecimal("20"), EG, GRUPO, 1, "G01", "Bases de datos",
                Notificacion.TIPO_ALERTA_PERDIDA_INASISTENCIA, new Persona(UUID.randomUUID(), "Est Uno", "est@x.co"),
                new Persona(USUARIO_DOC, "Doc Uno", "doc@x.co"), creada);
        // el SP cuenta 2: la creada (con novedad) y una reabierta de otra matricula
        when(repositorio.evaluar(GRUPO, null)).thenReturn(new ResultadoEvaluacion(1, 0, 0, 2, List.of(novedad)));
        when(repositorio.consultarRevisionesPendientesDocente(GRUPO, null, 2)).thenReturn(List.of(
                new RevisionPendienteDocente(creada, USUARIO_DOC, EG, GRUPO),
                new RevisionPendienteDocente(REVISION, USUARIO_DOC, UUID.randomUUID(), GRUPO)));
        when(revisiones.consultarDestinatarios(USUARIO_DOC, REVISION)).thenReturn(List.of(docente()));

        servicio.evaluarYAvisar(GRUPO, null);

        final ArgumentCaptor<Notificacion> avisos = ArgumentCaptor.forClass(Notificacion.class);
        // alerta principal al estudiante + revision creada + una sola reapertura
        verify(notificaciones, org.mockito.Mockito.times(3)).notificar(avisos.capture());
        assertEquals(1, avisos.getAllValues().stream().filter(a -> REVISION.toString().equals(a.datos().get("idRevision"))).count());
        verify(revisiones, never()).consultarDestinatarios(USUARIO_DOC, creada);
    }

    @Test
    void sin_fila_de_docente_entre_los_destinatarios_publica_el_evento_y_no_envia_correo() {
        when(repositorio.evaluar(GRUPO, null)).thenReturn(sinNovedades(1));
        when(repositorio.consultarRevisionesPendientesDocente(GRUPO, null, 1))
                .thenReturn(List.of(new RevisionPendienteDocente(REVISION, USUARIO_DOC, EG, GRUPO)));
        when(revisiones.consultarDestinatarios(USUARIO_DOC, REVISION)).thenReturn(List.of(estudiante()));

        servicio.evaluarYAvisar(GRUPO, null);

        verify(notificaciones, never()).notificar(any());
        verify(realtime).publish(any());
    }

    @Test
    void los_fallos_de_la_reapertura_no_se_propagan_ni_impiden_los_demas_avisos() {
        when(repositorio.evaluar(GRUPO, null)).thenReturn(sinNovedades(1));
        when(repositorio.consultarRevisionesPendientesDocente(GRUPO, null, 1)).thenThrow(new IllegalStateException("db"));
        servicio.evaluarYAvisar(GRUPO, null);
        verifyNoInteractions(notificaciones, realtime);

        doReturn(List.of(new RevisionPendienteDocente(REVISION, USUARIO_DOC, EG, GRUPO)))
                .when(repositorio).consultarRevisionesPendientesDocente(GRUPO, null, 1);
        doThrow(new IllegalStateException("db")).when(revisiones).consultarDestinatarios(USUARIO_DOC, REVISION);
        servicio.evaluarYAvisar(GRUPO, null);
        verify(realtime).publish(any());

        doReturn(List.of(docente())).when(revisiones).consultarDestinatarios(USUARIO_DOC, REVISION);
        doThrow(new IllegalStateException("smtp")).when(notificaciones).notificar(any());
        doThrow(new IllegalStateException("sse")).when(realtime).publish(any());
        servicio.evaluarYAvisar(GRUPO, null);
    }

    @Test
    void una_reapertura_sin_usuario_docente_no_publica_evento() {
        when(repositorio.evaluar(GRUPO, null)).thenReturn(sinNovedades(1));
        when(repositorio.consultarRevisionesPendientesDocente(GRUPO, null, 1))
                .thenReturn(List.of(new RevisionPendienteDocente(REVISION, null, EG, GRUPO)));

        servicio.evaluarYAvisar(GRUPO, null);

        verifyNoInteractions(notificaciones, realtime, revisiones);
    }

    @Test
    void los_constructores_exigen_sus_colaboradores() {
        assertThrows(NullPointerException.class, () -> new AvisoAlertasInasistenciaService(null, revisiones, notificaciones, realtime));
        assertThrows(NullPointerException.class, () -> new AvisoAlertasInasistenciaService(repositorio, null, notificaciones, realtime));
        assertThrows(NullPointerException.class, () -> new AvisoAlertasInasistenciaService(repositorio, revisiones, null, realtime));
        assertThrows(NullPointerException.class, () -> new AvisoAlertasInasistenciaService(repositorio, revisiones, notificaciones, null));
    }
}
