package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.scheduler;

import co.edu.uco.asistenciasuco.application.features.sesion.recalcularsesionesfuturaszona.primaryports.RecalcularSesionesFuturasZonaInputPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Objects;

/**
 * UTC-ZONA-001: job diario del SERVIDOR que guarda la hora local y la zona de las sesiones futuras y recalcula su instante
 * UTC si cambiaron las reglas de la zona (mismo patron que {@link CargaFestivosScheduler}). Cada pasada abre su propia
 * correlacion y nunca propaga excepciones.
 */
public final class RecalculoSesionesFuturasZonaScheduler extends AbstractDaemonScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(RecalculoSesionesFuturasZonaScheduler.class);

    private final RecalcularSesionesFuturasZonaInputPort recalcular;

    public RecalculoSesionesFuturasZonaScheduler(
            final RecalcularSesionesFuturasZonaInputPort recalcular,
            final Duration retardoInicial,
            final Duration tick
    ) {
        super("recalculo-sesiones-zona", retardoInicial, tick);
        this.recalcular = Objects.requireNonNull(recalcular, "RecalcularSesionesFuturasZonaInputPort es obligatorio.");
    }

    /** Una pasada completa; visible para pruebas. */
    @Override
    public void ejecutarPasada() {
        ejecutarConCorrelacion(() -> {
            final int recalculadas = recalcular.execute();
            if (recalculadas > 0) {
                LOGGER.info("Pasada de recalculo de sesiones futuras por zona completada. sesionesRecalculadas={}", recalculadas);
            }
        }, exception -> LOGGER.error("Fallo la pasada de recalculo de sesiones futuras por zona: {}",
                exception.getClass().getSimpleName()));
    }
}
