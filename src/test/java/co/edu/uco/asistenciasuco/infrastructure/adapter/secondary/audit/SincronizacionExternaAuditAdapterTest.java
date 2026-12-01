package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.audit;

import co.edu.uco.asistenciasuco.application.secondaryports.audit.SincronizacionExternaAuditPort.Origen;
import co.edu.uco.asistenciasuco.application.secondaryports.audit.SincronizacionExternaAuditPort.RegistroSincronizacion;
import co.edu.uco.asistenciasuco.infrastructure.audit.contract.AuditEventPublisher;
import co.edu.uco.asistenciasuco.infrastructure.audit.model.AuditActorType;
import co.edu.uco.asistenciasuco.infrastructure.audit.model.AuditEvent;
import co.edu.uco.asistenciasuco.infrastructure.audit.model.AuditOutcome;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** H-06 / HU172: forma del evento que queda en dbo.AuditoriaEvento por un cambio externo. */
class SincronizacionExternaAuditAdapterTest {

    private final AuditEventPublisher publisher = mock(AuditEventPublisher.class);
    private final SincronizacionExternaAuditAdapter adapter = new SincronizacionExternaAuditAdapter(publisher);

    private AuditEvent publicado() {
        final ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(publisher).publish(captor.capture());
        return captor.getValue();
    }

    @Test
    void exito_usa_actor_de_sistema_del_origen_y_guarda_valores_en_metadata() {
        adapter.registrar(new RegistroSincronizacion(Origen.CATALOGO_PARAMETROS, "SINCRONIZAR_PARAMETRO_EXTERNO",
                "MATRICULA_QR.HABILITADA", "true", "false", true, "APLICADO", "e1", "MetadataUpdated", null));

        final AuditEvent e = publicado();
        assertEquals("Catalogo de Parametros", e.actorId());
        assertEquals(AuditActorType.SYSTEM, e.actorType());
        assertEquals("SINCRONIZAR_PARAMETRO_EXTERNO", e.action());
        assertEquals("PARAMETRO_CATALOGO_EXTERNO", e.resourceType());
        assertEquals("MATRICULA_QR.HABILITADA", e.resourceId());
        assertEquals(AuditOutcome.SUCCESS, e.outcome());
        assertEquals(200, e.httpStatus());
        assertEquals("PULSAR", e.httpMethod());
        assertNull(e.errorCode());
        assertEquals("true", e.metadata().get("valorAnterior"));
        assertEquals("false", e.metadata().get("valorNuevo"));
        assertEquals("e1", e.metadata().get("idEvento"));
    }

    @Test
    void fallo_lleva_codigo_de_error_estado_409_y_prefiere_el_actor_del_evento() {
        adapter.registrar(new RegistroSincronizacion(Origen.MESSAGEUCOLAB, "SINCRONIZAR_MENSAJE_EXTERNO",
                "VAL_001", null, null, false, "NO_LEGIBLE", null, "MessageUpdated", "admin@uco"));

        final AuditEvent e = publicado();
        assertEquals("admin@uco", e.actorId());
        assertEquals(AuditOutcome.FAILURE, e.outcome());
        assertEquals(409, e.httpStatus());
        assertEquals("NO_LEGIBLE", e.errorCode());
        assertEquals("MENSAJE_CATALOGO_EXTERNO", e.resourceType());
    }

    @Test
    void recurso_sensible_oculta_los_valores_y_los_largos_se_recortan() {
        adapter.registrar(new RegistroSincronizacion(Origen.CATALOGO_PARAMETROS, "A", "SEGURIDAD.CLAVE_SECRET", "x", "y", true,
                "APLICADO", null, "t", null));
        assertEquals("[REDACTED]", publicado().metadata().get("valorNuevo"));
    }

    @Test
    void un_fallo_del_publicador_no_se_propaga() {
        doThrow(new IllegalStateException("bd caida")).when(publisher).publish(any());
        assertDoesNotThrow(() -> adapter.registrar(new RegistroSincronizacion(Origen.MESSAGEUCOLAB, "A", "r", null, "n", true,
                "ACTUALIZADO", null, "t", null)));
    }

    @Test
    void publicador_obligatorio() {
        assertThrows(NullPointerException.class, () -> new SincronizacionExternaAuditAdapter(null));
    }
}
