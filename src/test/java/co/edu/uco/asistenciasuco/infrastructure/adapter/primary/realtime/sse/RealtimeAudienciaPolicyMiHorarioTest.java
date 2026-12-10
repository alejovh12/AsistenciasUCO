package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse;

import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse.RealtimeAudienciaPolicy.Audiencia;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** E2E P3 (Ola 3 F-04): «Mi horario» del estudiante recarga cuando se aprueba una sesion extraordinaria (canal de usuario). */
class RealtimeAudienciaPolicyMiHorarioTest {

    private final RealtimeAudienciaPolicy politica = RealtimeAudienciaPolicy.porDefecto();
    private final UUID estudiante = UUID.randomUUID();

    @Test
    void sesion_manual_creada_llega_al_estudiante_destinatario_por_su_canal_de_usuario() {
        assertTrue(politica.entregaA("SESION_MANUAL_CREADA", Audiencia.DESTINATARIO));
        assertTrue(politica.entrega("SESION_MANUAL_CREADA", Set.of(Audiencia.DESTINATARIO), estudiante, Set.of(estudiante)));
    }

    @Test
    void sesion_manual_creada_no_llega_a_un_usuario_que_no_es_destinatario() {
        assertFalse(politica.entrega("SESION_MANUAL_CREADA", Set.of(Audiencia.DESTINATARIO), UUID.randomUUID(), Set.of(estudiante)));
    }

    @Test
    void la_solicitud_pendiente_sigue_sin_llegar_a_los_estudiantes() {
        assertFalse(politica.entregaA("SESION_SOLICITUD_CREADA", Audiencia.DESTINATARIO));
    }
}
