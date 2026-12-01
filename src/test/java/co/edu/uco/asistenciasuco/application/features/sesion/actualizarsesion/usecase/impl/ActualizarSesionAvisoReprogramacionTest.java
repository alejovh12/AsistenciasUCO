package co.edu.uco.asistenciasuco.application.features.sesion.actualizarsesion.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.sesion.actualizarsesion.usecase.domain.ActualizarSesionDomain;
import co.edu.uco.asistenciasuco.application.features.sesion.common.ContratoHorarioSesion;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.Notificacion;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.NotificacionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionCancelacionRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionCancelacionRepositoryPort.DestinatarioSesionCancelada;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionProcedenciaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.CancelacionSesionProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.SesionProcedenciaRepositoryProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * E2E H-23: reprogramar (cambiar fecha u hora) avisa a los estudiantes con SESION_REPROGRAMADA y el horario anterior y el nuevo;
 * renombrar, una sesion pendiente o cancelada, o un fallo del aviso no lo hacen ni cambian la respuesta.
 */
class ActualizarSesionAvisoReprogramacionTest {

    private final SesionRepositoryPort sesionRepositoryPort = mock(SesionRepositoryPort.class);
    private final InstitutionalScopePort scope = mock(InstitutionalScopePort.class);
    private final SesionProcedenciaQueryPort sesiones = mock(SesionProcedenciaQueryPort.class);
    private final SesionCancelacionRepositoryPort destinatarios = mock(SesionCancelacionRepositoryPort.class);
    private final NotificacionPort notificaciones = mock(NotificacionPort.class);
    private final ActualizarSesionUseCaseImpl useCase =
            new ActualizarSesionUseCaseImpl(sesionRepositoryPort, scope, sesiones, destinatarios, notificaciones);

    private final UUID usuario = UUID.randomUUID();
    private final UUID sesion = UUID.randomUUID();
    // 2026-12-09 16:00-18:00Z = 11:00-13:00 hora de Bogota
    private final LocalDateTime inicioAntes = LocalDateTime.of(2026, 12, 9, 16, 0);
    private final LocalDateTime finAntes = LocalDateTime.of(2026, 12, 9, 18, 0);

    private SesionProcedenciaRepositoryProjection antes(final String procedencia, final CancelacionSesionProjection cancelacion,
                                                        final boolean pendiente) {
        return new SesionProcedenciaRepositoryProjection(sesion, UUID.randomUUID(), "Sesion 2", 2, "S2", 3, "1", "G1",
                inicioAntes, finAntes, procedencia, cancelacion, pendiente ? "PENDIENTE" : null, pendiente);
    }

    private ActualizarSesionDomain dominioV2(final LocalDateTime inicio, final LocalDateTime fin) {
        return new ActualizarSesionDomain(sesion, "Sesion 2", inicio, fin, usuario, ContratoHorarioSesion.UTC_CONFIRMADO_V2);
    }

    private void preparar(final SesionProcedenciaRepositoryProjection previa, final LocalDateTime nuevoInicio, final LocalDateTime nuevoFin) {
        when(scope.findDocenteIdByUsuario(usuario)).thenReturn(Optional.of(UUID.randomUUID()));
        when(sesiones.consultarSesion(sesion)).thenReturn(Optional.of(previa));
        when(destinatarios.consultarDestinatariosSesionProgramada(sesion, usuario)).thenReturn(List.of(
                new DestinatarioSesionCancelada(UUID.randomUUID(), UUID.randomUUID(), "Isabella Montoya", "i@uco.edu.co",
                        "Programacion I", "G1 de Programacion I", "Maria Rostagno", nuevoInicio, nuevoFin, null),
                new DestinatarioSesionCancelada(UUID.randomUUID(), UUID.randomUUID(), "Mateo Giraldo", "m@uco.edu.co",
                        "Programacion I", "G1 de Programacion I", "Maria Rostagno", nuevoInicio, nuevoFin, null)));
    }

    @Test
    void cambiar_la_hora_avisa_a_los_estudiantes_con_el_horario_anterior_y_el_nuevo() {
        final LocalDateTime inicio = LocalDateTime.of(2026, 12, 9, 13, 0);
        final LocalDateTime fin = LocalDateTime.of(2026, 12, 9, 15, 0);
        preparar(antes("UTC_V2", null, false), inicio, fin);

        useCase.execute(dominioV2(inicio, fin));

        final ArgumentCaptor<Notificacion> captor = ArgumentCaptor.forClass(Notificacion.class);
        verify(notificaciones).notificar(captor.capture());
        final Notificacion aviso = captor.getValue();
        assertEquals(Notificacion.TIPO_SESION_REPROGRAMADA, aviso.tipo());
        assertEquals(2, aviso.destinatarios().size());
        assertEquals("09/12/2026", aviso.datos().get("fechaAnterior"));
        assertEquals("11:00", aviso.datos().get("horaInicioAnterior"));
        assertEquals("13:00", aviso.datos().get("horaFinAnterior"));
        assertEquals("08:00", aviso.datos().get("horaInicio"));
        assertEquals("10:00", aviso.datos().get("horaFin"));
        assertEquals("Maria Rostagno", aviso.datos().get("docente"));
        assertTrue(aviso.mensaje().contains("Antes: 09/12/2026 de 11:00 a 13:00. Ahora: 09/12/2026 de 08:00 a 10:00."));
        verify(sesionRepositoryPort).actualizarSesion(any());
    }

    @Test
    void renombrar_sin_mover_el_horario_no_avisa() {
        preparar(antes("UTC_V2", null, false), inicioAntes, finAntes);

        useCase.execute(new ActualizarSesionDomain(sesion, "Otro nombre", inicioAntes, finAntes, usuario, ContratoHorarioSesion.UTC_CONFIRMADO_V2));

        verify(sesionRepositoryPort).actualizarSesion(any());
        verify(notificaciones, never()).notificar(any());
    }

    @Test
    void una_sesion_v1_confirmada_con_el_mismo_instante_por_v2_no_cuenta_como_cambio() {
        // v1 guarda la hora local (11:00-13:00 Bogota); v2 envia el mismo instante en UTC (16:00-18:00Z)
        preparar(new SesionProcedenciaRepositoryProjection(sesion, UUID.randomUUID(), "S", 2, "S2", 3, "1", "G1",
                LocalDateTime.of(2026, 12, 9, 11, 0), LocalDateTime.of(2026, 12, 9, 13, 0), null), inicioAntes, finAntes);

        useCase.execute(dominioV2(inicioAntes, finAntes));

        verify(notificaciones, never()).notificar(any());
    }

    @Test
    void una_sesion_v1_que_se_mueve_avisa_con_su_hora_local_anterior() {
        final LocalDateTime inicio = LocalDateTime.of(2026, 12, 9, 8, 0);
        final LocalDateTime fin = LocalDateTime.of(2026, 12, 9, 10, 0);
        preparar(new SesionProcedenciaRepositoryProjection(sesion, UUID.randomUUID(), "S", 2, "S2", 3, "1", "G1",
                LocalDateTime.of(2026, 12, 9, 11, 0), LocalDateTime.of(2026, 12, 9, 13, 0), null), inicio, fin);

        useCase.execute(new ActualizarSesionDomain(sesion, "S", inicio, fin, usuario));

        final ArgumentCaptor<Notificacion> captor = ArgumentCaptor.forClass(Notificacion.class);
        verify(notificaciones).notificar(captor.capture());
        assertEquals("11:00", captor.getValue().datos().get("horaInicioAnterior"));
        assertEquals("08:00", captor.getValue().datos().get("horaInicio"));
    }

    @Test
    void una_solicitud_pendiente_o_una_sesion_cancelada_no_avisan() {
        final LocalDateTime inicio = LocalDateTime.of(2026, 12, 9, 13, 0);
        final LocalDateTime fin = LocalDateTime.of(2026, 12, 9, 15, 0);
        preparar(antes("UTC_V2", null, true), inicio, fin);
        useCase.execute(dominioV2(inicio, fin));
        preparar(antes("UTC_V2", mock(CancelacionSesionProjection.class), false), inicio, fin);
        useCase.execute(dominioV2(inicio, fin));

        verify(notificaciones, never()).notificar(any());
    }

    @Test
    void sin_destinatarios_no_hay_aviso() {
        final LocalDateTime inicio = LocalDateTime.of(2026, 12, 9, 13, 0);
        final LocalDateTime fin = LocalDateTime.of(2026, 12, 9, 15, 0);
        preparar(antes("UTC_V2", null, false), inicio, fin);
        when(destinatarios.consultarDestinatariosSesionProgramada(sesion, usuario)).thenReturn(List.of());

        useCase.execute(dominioV2(inicio, fin));

        verify(notificaciones, never()).notificar(any());
    }

    @Test
    void un_fallo_del_aviso_o_de_la_lectura_previa_no_cambia_la_respuesta() {
        final LocalDateTime inicio = LocalDateTime.of(2026, 12, 9, 13, 0);
        final LocalDateTime fin = LocalDateTime.of(2026, 12, 9, 15, 0);
        preparar(antes("UTC_V2", null, false), inicio, fin);
        org.mockito.Mockito.doThrow(new IllegalStateException("canal caido")).when(notificaciones).notificar(any());
        useCase.execute(dominioV2(inicio, fin));
        when(sesiones.consultarSesion(sesion)).thenThrow(new IllegalStateException("db"));
        useCase.execute(dominioV2(inicio, fin));
        org.mockito.Mockito.doReturn(Optional.empty()).when(sesiones).consultarSesion(sesion);
        useCase.execute(dominioV2(inicio, fin));

        verify(sesionRepositoryPort, org.mockito.Mockito.times(3)).actualizarSesion(any());
    }

    @Test
    void si_la_actualizacion_falla_no_hay_aviso() {
        final LocalDateTime inicio = LocalDateTime.of(2026, 12, 9, 13, 0);
        final LocalDateTime fin = LocalDateTime.of(2026, 12, 9, 15, 0);
        preparar(antes("UTC_V2", null, false), inicio, fin);
        org.mockito.Mockito.doThrow(new IllegalStateException("SES_030")).when(sesionRepositoryPort).actualizarSesion(any());

        try {
            useCase.execute(dominioV2(inicio, fin));
        } catch (final IllegalStateException esperado) {
            // la validacion de la DB (por ejemplo SES_030) corta antes del aviso
        }

        verify(notificaciones, never()).notificar(any());
    }
}
