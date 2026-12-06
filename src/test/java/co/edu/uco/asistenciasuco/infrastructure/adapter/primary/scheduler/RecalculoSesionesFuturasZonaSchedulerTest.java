package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.scheduler;

import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UTC-ZONA-001: job diario de recalculo de sesiones futuras: correlacion propia por pasada y sin propagar fallos. */
class RecalculoSesionesFuturasZonaSchedulerTest {

    @AfterEach
    void limpiar() {
        CorrelationIdContext.clear();
    }

    @Test
    void cada_pasada_abre_y_cierra_su_propia_correlacion() {
        final AtomicReference<UUID> vista = new AtomicReference<>();
        final AtomicInteger llamadas = new AtomicInteger();
        final RecalculoSesionesFuturasZonaScheduler scheduler = new RecalculoSesionesFuturasZonaScheduler(() -> {
            vista.set(CorrelationIdContext.get());
            return llamadas.incrementAndGet();
        }, Duration.ofMinutes(10), Duration.ofHours(24));

        scheduler.ejecutarPasada();
        scheduler.ejecutarPasada();

        assertNotNull(vista.get());
        assertNull(CorrelationIdContext.get());
        assertEquals(2, llamadas.get());
    }

    @Test
    void sin_cambios_no_falla_y_un_error_no_se_propaga() {
        assertDoesNotThrow(() -> new RecalculoSesionesFuturasZonaScheduler(() -> 0, Duration.ZERO, Duration.ofHours(24))
                .ejecutarPasada());
        assertDoesNotThrow(() -> new RecalculoSesionesFuturasZonaScheduler(() -> {
            throw new IllegalStateException("db caida");
        }, Duration.ZERO, Duration.ofHours(24)).ejecutarPasada());
        assertNull(CorrelationIdContext.get());
    }

    @Test
    void start_y_stop_son_idempotentes() {
        final RecalculoSesionesFuturasZonaScheduler scheduler =
                new RecalculoSesionesFuturasZonaScheduler(() -> 0, Duration.ofHours(1), Duration.ofHours(24));
        assertFalse(scheduler.isRunning());
        scheduler.start();
        scheduler.start();
        assertTrue(scheduler.isRunning());
        scheduler.stop();
        scheduler.stop();
        assertFalse(scheduler.isRunning());
    }

    @Test
    void exige_el_caso_de_uso() {
        final Duration unaHora = Duration.ofHours(1);
        assertThrows(NullPointerException.class, () -> new RecalculoSesionesFuturasZonaScheduler(null, unaHora, unaHora));
    }
}
