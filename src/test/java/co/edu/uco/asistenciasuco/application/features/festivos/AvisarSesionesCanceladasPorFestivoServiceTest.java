package co.edu.uco.asistenciasuco.application.features.festivos;

import co.edu.uco.asistenciasuco.application.features.festivos.common.AvisarSesionesCanceladasPorFestivoService;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.Notificacion;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.NotificacionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeEvent;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.DiaFestivoRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.DiaFestivoRepositoryPort.DestinatarioFestivo;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** E2E P3 F-09: la recarga de festivos avisa por correo (outbox) y por realtime las sesiones que cancela. */
class AvisarSesionesCanceladasPorFestivoServiceTest {

    private static final UUID ADMIN = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000001");
    private static final UUID GRUPO = UUID.fromString("bbbbbbbb-0000-0000-0000-000000000001");
    private static final UUID SESION_1 = UUID.fromString("cccccccc-0000-0000-0000-000000000001");
    private static final UUID SESION_2 = UUID.fromString("cccccccc-0000-0000-0000-000000000002");
    private static final UUID DOCENTE = UUID.fromString("dddddddd-0000-0000-0000-000000000001");
    private static final UUID EST_1 = UUID.fromString("eeeeeeee-0000-0000-0000-000000000001");
    private static final UUID EST_2 = UUID.fromString("eeeeeeee-0000-0000-0000-000000000002");
    private static final LocalDateTime INICIO_1 = LocalDateTime.of(2027, 5, 1, 13, 0);
    private static final LocalDateTime INICIO_2 = LocalDateTime.of(2027, 5, 8, 13, 0);

    private final DiaFestivoRepositoryPort repositorio = mock(DiaFestivoRepositoryPort.class);
    private final NotificacionPort notificaciones = mock(NotificacionPort.class);
    private final RealtimePublisherPort realtime = mock(RealtimePublisherPort.class);
    private final AvisarSesionesCanceladasPorFestivoService servicio =
            new AvisarSesionesCanceladasPorFestivoService(repositorio, notificaciones, realtime);

    private static DestinatarioFestivo fila(final String rol, final UUID usuario, final UUID sesion, final LocalDateTime inicio) {
        return new DestinatarioFestivo(rol, usuario, "Persona " + usuario.toString().substring(0, 2), "p@uco.edu.co", sesion, GRUPO,
                "Ingenieria de Software", "G01", "Maria Rostagno", inicio, inicio.plusHours(2), "Festivo: Dia del Trabajo");
    }

    @Test
    void un_correo_por_persona_con_el_resumen_y_un_evento_por_grupo_a_sus_estudiantes() {
        when(repositorio.consultarDestinatariosAplicacion(ADMIN)).thenReturn(List.of(
                fila("ESTUDIANTE", EST_1, SESION_1, INICIO_1), fila("ESTUDIANTE", EST_1, SESION_2, INICIO_2),
                fila("ESTUDIANTE", EST_2, SESION_1, INICIO_1), fila("ESTUDIANTE", EST_2, SESION_1, INICIO_1),
                fila("DOCENTE", DOCENTE, SESION_1, INICIO_1), fila("DOCENTE", DOCENTE, SESION_2, INICIO_2)));

        servicio.avisar(ADMIN);

        final ArgumentCaptor<Notificacion> avisos = ArgumentCaptor.forClass(Notificacion.class);
        verify(notificaciones, times(3)).notificar(avisos.capture());
        final Notificacion est1 = avisos.getAllValues().getFirst();
        assertEquals(Notificacion.TIPO_FESTIVO_CLASES_CANCELADAS_ESTUDIANTE, est1.tipo());
        assertEquals(EST_1, est1.destinatarios().getFirst().idUsuario());
        assertTrue(est1.datos().get("clases").contains("01/05/2027 08:00 a 10:00"));
        assertTrue(est1.datos().get("clases").contains("08/05/2027 08:00 a 10:00"));
        assertEquals("Festivo: Dia del Trabajo", est1.datos().get("motivo"));
        assertEquals(1, avisos.getAllValues().get(1).datos().get("clases").split("; ").length);
        final Notificacion docente = avisos.getAllValues().get(2);
        assertEquals(Notificacion.TIPO_FESTIVO_CLASES_CANCELADAS_DOCENTE, docente.tipo());
        assertTrue(docente.datos().containsKey("docente"));

        final ArgumentCaptor<RealtimeEvent> eventos = ArgumentCaptor.forClass(RealtimeEvent.class);
        verify(realtime).publish(eventos.capture());
        final RealtimeEvent evento = eventos.getValue();
        assertEquals("SESION_CANCELADA", evento.type());
        assertEquals("FESTIVO", evento.payload().get("tipo"));
        assertEquals(GRUPO.toString(), evento.payload().get("grupo"));
        assertEquals(SESION_1.toString(), evento.payload().get("sesion"));
        assertEquals(Set.of(EST_1, EST_2), evento.destinatariosUsuario());
    }

    @Test
    void sin_filas_no_avisa_nada() {
        when(repositorio.consultarDestinatariosAplicacion(ADMIN)).thenReturn(List.of());
        servicio.avisar(ADMIN);
        verify(notificaciones, never()).notificar(any());
        verify(realtime, never()).publish(any());
    }

    @Test
    void ignora_filas_sin_persona_o_sin_grupo_y_sobrevive_a_fallos_de_correo_y_realtime() {
        final DestinatarioFestivo sinUsuario = new DestinatarioFestivo("ESTUDIANTE", null, null, null, SESION_1, GRUPO, null, null, null,
                INICIO_1, INICIO_1.plusHours(2), null);
        final DestinatarioFestivo sinGrupo = new DestinatarioFestivo("ESTUDIANTE", EST_1, null, null, SESION_1, null, null, null, null,
                null, null, null);
        when(repositorio.consultarDestinatariosAplicacion(ADMIN)).thenReturn(List.of(sinUsuario, sinGrupo, fila("ESTUDIANTE", EST_2, SESION_1, INICIO_1)));
        doThrow(new IllegalStateException("outbox")).when(notificaciones).notificar(any());
        doThrow(new IllegalStateException("sse")).when(realtime).publish(any());

        servicio.avisar(ADMIN);

        verify(notificaciones, times(2)).notificar(any());
        verify(realtime).publish(any());
    }

    @Test
    void un_fallo_al_consultar_destinatarios_no_se_propaga() {
        when(repositorio.consultarDestinatariosAplicacion(ADMIN)).thenThrow(new IllegalStateException("bd"));
        servicio.avisar(ADMIN);
        verify(notificaciones, never()).notificar(any());
    }

    @Test
    void exige_sus_dependencias() {
        assertThrows(NullPointerException.class, () -> new AvisarSesionesCanceladasPorFestivoService(null, notificaciones, realtime));
        assertThrows(NullPointerException.class, () -> new AvisarSesionesCanceladasPorFestivoService(repositorio, null, realtime));
        assertThrows(NullPointerException.class, () -> new AvisarSesionesCanceladasPorFestivoService(repositorio, notificaciones, null));
    }
}
