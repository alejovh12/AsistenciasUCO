package co.edu.uco.asistenciasuco.infrastructure.config.wiring;

import co.edu.uco.asistenciasuco.application.features.sesion.recalcularsesionesfuturaszona.primaryports.RecalcularSesionesFuturasZonaInputPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionHorarioLocalRepositoryPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.scheduler.RecalculoSesionesFuturasZonaScheduler;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** UTC-ZONA-001: el Composition Root une el caso de uso con el puerto y crea el job sin arrancarlo. */
class SesionHorarioLocalWiringConfigurationTest {

    private final SesionHorarioLocalWiringConfiguration configuracion = new SesionHorarioLocalWiringConfiguration();

    @Test
    void el_caso_de_uso_delega_en_el_puerto_y_el_job_queda_detenido() {
        final SesionHorarioLocalRepositoryPort puerto = mock(SesionHorarioLocalRepositoryPort.class);
        when(puerto.recalcularSesionesFuturas()).thenReturn(List.of());

        final RecalcularSesionesFuturasZonaInputPort casoDeUso = configuracion.recalcularSesionesFuturasZonaInputPort(puerto);
        assertEquals(0, casoDeUso.execute());
        verify(puerto).recalcularSesionesFuturas();

        final RecalculoSesionesFuturasZonaScheduler job = configuracion.recalculoSesionesFuturasZonaScheduler(
                casoDeUso, Duration.ofMinutes(10), Duration.ofHours(24));
        assertFalse(job.isRunning());
    }
}
