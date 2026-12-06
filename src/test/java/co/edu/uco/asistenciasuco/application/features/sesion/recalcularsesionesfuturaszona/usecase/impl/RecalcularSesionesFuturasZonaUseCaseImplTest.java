package co.edu.uco.asistenciasuco.application.features.sesion.recalcularsesionesfuturaszona.usecase.impl;

import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionHorarioLocalRepositoryPort.SesionRecalculada;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** UTC-ZONA-001: el caso de uso delega en la BD y devuelve cuantas sesiones futuras cambiaron de instante UTC. */
class RecalcularSesionesFuturasZonaUseCaseImplTest {

    @Test
    void devuelve_cuantas_sesiones_recalculo_la_base_de_datos() {
        final Instant antes = Instant.parse("2027-03-01T13:00:00Z");
        final SesionRecalculada recalculada = new SesionRecalculada(UUID.randomUUID(), UUID.randomUUID(),
                antes, antes.plusSeconds(7200), antes.plusSeconds(3600), antes.plusSeconds(10800));

        assertEquals(2, new RecalcularSesionesFuturasZonaUseCaseImpl(() -> List.of(recalculada, recalculada)).execute());
        assertEquals(0, new RecalcularSesionesFuturasZonaUseCaseImpl(List::of).execute());
    }

    @Test
    void exige_el_repositorio() {
        assertThrows(NullPointerException.class, () -> new RecalcularSesionesFuturasZonaUseCaseImpl(null));
    }
}
