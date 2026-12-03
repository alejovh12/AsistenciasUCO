package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse;

import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse.RealtimeAudienciaPolicy.Audiencia;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * H-39 (contrato de eventos 1.1.0): los eventos de reclamo y de retiro de matricula solo llegan a los usuarios nombrados (el estudiante
 * y el docente titular) y {@code SESION_CANCELADA} suma la audiencia DESTINATARIO a las del grupo para que el estudiante la reciba por
 * su canal de usuario.
 */
class RealtimeAudienciaPolicyH39Test {

    private static final UUID ESTUDIANTE = UUID.randomUUID();
    private static final UUID OTRO = UUID.randomUUID();
    private final RealtimeAudienciaPolicy policy = RealtimeAudienciaPolicy.porDefecto();

    @ParameterizedTest
    @ValueSource(strings = {"RECLAMO_ASISTENCIA_RADICADO", "RECLAMO_ASISTENCIA_RETIRADO", "RECLAMO_ASISTENCIA_RESUELTO", "ESTUDIANTE_RETIRADO"})
    void los_eventos_de_reclamo_y_retiro_son_solo_para_los_destinatarios(final String tipo) {
        assertEquals(EnumSet.of(Audiencia.DESTINATARIO), policy.audienciasDe(tipo));
        assertTrue(policy.tiposConocidos().contains(tipo));
        assertTrue(policy.entrega(tipo, Set.of(Audiencia.ESTUDIANTE_GRUPO), ESTUDIANTE, Set.of(ESTUDIANTE)));
        assertFalse(policy.entrega(tipo, Set.of(Audiencia.ESTUDIANTE_GRUPO), OTRO, Set.of(ESTUDIANTE)));
        assertFalse(policy.entrega(tipo, Set.of(Audiencia.DOCENTE_TITULAR, Audiencia.AMBITO_GRUPO), OTRO, Set.of(ESTUDIANTE)));
        assertFalse(policy.entrega(tipo, Set.of(Audiencia.ESTUDIANTE_GRUPO), ESTUDIANTE, Set.of()));
    }

    @Test
    void sesion_cancelada_conserva_el_grupo_completo_y_suma_destinatario() {
        assertEquals(EnumSet.of(Audiencia.DOCENTE_TITULAR, Audiencia.ESTUDIANTE_GRUPO, Audiencia.AMBITO_GRUPO, Audiencia.DESTINATARIO),
                policy.audienciasDe("SESION_CANCELADA"));
        // Canal de usuario del estudiante (sin audiencias de grupo): llega solo si es destinatario explicito.
        assertTrue(policy.entrega("SESION_CANCELADA", Set.of(), ESTUDIANTE, Set.of(ESTUDIANTE)));
        assertFalse(policy.entrega("SESION_CANCELADA", Set.of(), OTRO, Set.of(ESTUDIANTE)));
        // Canal de grupo: sigue entregandose por audiencia sin necesidad de destinatarios.
        assertTrue(policy.entrega("SESION_CANCELADA", Set.of(Audiencia.ESTUDIANTE_GRUPO), OTRO, Set.of()));
        assertTrue(policy.entrega("SESION_CANCELADA", Set.of(Audiencia.DOCENTE_TITULAR), OTRO, Set.of()));
    }

    @Test
    void un_tipo_parecido_no_hereda_la_audiencia() {
        assertEquals(Set.of(Audiencia.DOCENTE_TITULAR), policy.audienciasDe("RECLAMO_ASISTENCIA_RADICADO_X"));
        assertEquals(Set.of(Audiencia.DOCENTE_TITULAR), policy.audienciasDe("estudiante_retirado"));
    }
}
