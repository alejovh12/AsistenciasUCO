package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.scheduler;

import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.primaryports.DepurarSoportesBorradorInputPort;
import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.primaryports.DepurarSoportesBorradorInputPort.Resultado;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** DEUDA-001 P3 (TD-CULM001-D-04): job del servidor; correlacion propia por pasada, un fallo no lo detiene, arranque y parada. */
class DepuracionSoportesBorradorSchedulerTest {

    @Test
    void la_pasada_abre_su_correlacion_y_la_limpia() {
        final AtomicReference<UUID> vista = new AtomicReference<>();
        final DepurarSoportesBorradorInputPort depurar = () -> {
            vista.set(CorrelationIdContext.get());
            return new Resultado(0, 0, 0);
        };
        new DepuracionSoportesBorradorScheduler(depurar, Duration.ofMinutes(1), Duration.ofHours(24)).ejecutarPasada();
        assertNotNull(vista.get());
        assertNull(CorrelationIdContext.get());
    }

    @Test
    void conserva_la_correlacion_existente_y_un_fallo_no_se_propaga() {
        final UUID existente = UUID.randomUUID();
        CorrelationIdContext.set(existente);
        try {
            final DepurarSoportesBorradorInputPort depurar = mock(DepurarSoportesBorradorInputPort.class);
            when(depurar.execute()).thenThrow(new IllegalStateException("db"));
            new DepuracionSoportesBorradorScheduler(depurar, Duration.ofMinutes(1), Duration.ofHours(24)).ejecutarPasada();
            verify(depurar, times(1)).execute();
            assertEquals(existente, CorrelationIdContext.get());
        } finally {
            CorrelationIdContext.clear();
        }
    }

    @Test
    void arranca_ejecuta_y_se_detiene() throws InterruptedException {
        final CountDownLatch pasada = new CountDownLatch(1);
        final DepuracionSoportesBorradorScheduler scheduler = new DepuracionSoportesBorradorScheduler(() -> {
            pasada.countDown();
            return new Resultado(0, 0, 0);
        }, Duration.ZERO, Duration.ofMillis(20));
        assertFalse(scheduler.isRunning());
        scheduler.start();
        assertTrue(scheduler.isRunning());
        assertTrue(pasada.await(2, TimeUnit.SECONDS));
        scheduler.stop();
        assertFalse(scheduler.isRunning());
    }

    @Test
    void valida_sus_argumentos() {
        final DepurarSoportesBorradorInputPort depurar = () -> new Resultado(0, 0, 0);
        final Duration unMinuto = Duration.ofMinutes(1);
        assertThrows(NullPointerException.class, () -> new DepuracionSoportesBorradorScheduler(null, unMinuto, unMinuto));
        assertThrows(NullPointerException.class, () -> new DepuracionSoportesBorradorScheduler(depurar, null, unMinuto));
        assertThrows(NullPointerException.class, () -> new DepuracionSoportesBorradorScheduler(depurar, unMinuto, null));
        assertThrows(IllegalArgumentException.class, () -> new DepuracionSoportesBorradorScheduler(depurar, unMinuto, Duration.ZERO));
    }
}
