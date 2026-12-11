package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.identity.drift;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * IAM-001 §3 (parte minima consumida por HU121/HU122): el desfase DB-IdP deja traza estructurada y la metrica
 * {@code identity_drift_total{operation}}. La persistencia en tabla y la reconciliacion siguen siendo de IAM-001.
 */
class MetricsUsuarioSincronizacionIdentidadAdapterTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final MetricsUsuarioSincronizacionIdentidadAdapter adapter = new MetricsUsuarioSincronizacionIdentidadAdapter(registry);

    private double contador(final String operacion) {
        return registry.counter("identity_drift_total", "operation", operacion).count();
    }

    @Test
    void registrar_incrementa_el_contador_de_la_operacion() {
        adapter.registrar(UUID.randomUUID(), "DESACTIVAR", "HTTP 500");
        adapter.registrar(UUID.randomUUID(), "DESACTIVAR", "HTTP 503");
        adapter.registrar(UUID.randomUUID(), "ACTUALIZAR", "conflicto de correo");

        assertEquals(2.0, contador("DESACTIVAR"));
        assertEquals(1.0, contador("ACTUALIZAR"));
        assertEquals(0.0, contador("REACTIVAR"));
    }

    @Test
    void registrar_tolera_valores_nulos_sin_lanzar() {
        assertDoesNotThrow(() -> adapter.registrar(null, "REACTIVAR", null));
        assertEquals(1.0, contador("REACTIVAR"));
    }

    @Test
    void registrar_no_repite_el_correlationId_que_ya_aporta_el_mdc() {
        final Logger logger = (Logger) LoggerFactory.getLogger(MetricsUsuarioSincronizacionIdentidadAdapter.class);
        final ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        CorrelationIdContext.set(UUID.randomUUID());
        try {
            adapter.registrar(UUID.randomUUID(), "CREAR", "HTTP 409");
            final ILoggingEvent evento = appender.list.get(appender.list.size() - 1);
            assertFalse(evento.getKeyValuePairs().stream().anyMatch(kv -> CorrelationIdContext.MDC_KEY.equals(kv.key)),
                    "El codificador JSON ya escribe correlationId desde el MDC; repetirlo descarta la linea.");
        } finally {
            CorrelationIdContext.clear();
            logger.detachAppender(appender);
        }
    }
}
