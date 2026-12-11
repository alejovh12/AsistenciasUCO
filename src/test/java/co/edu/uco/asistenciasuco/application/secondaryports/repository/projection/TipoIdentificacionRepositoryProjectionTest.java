package co.edu.uco.asistenciasuco.application.secondaryports.repository.projection;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TipoIdentificacionRepositoryProjectionTest {

    @Test
    void constructor_solo_transporta_los_datos_sin_validaciones_de_dominio() {
        final TipoIdentificacionRepositoryProjection entity = new TipoIdentificacionRepositoryProjection(
                null,
                " CC ",
                null
        );

        assertNull(entity.getId());
        assertEquals(" CC ", entity.getTipoIdentificacion());
        assertNull(entity.getNombre());
        assertNull(entity.getAdmiteLetras());
        assertNull(entity.getLongitudMinima());
        assertNull(entity.getLongitudMaxima());
    }

    @Test
    void constructor_completo_transporta_la_regla_de_formato_td006b() {
        final TipoIdentificacionRepositoryProjection entity = new TipoIdentificacionRepositoryProjection(
                null, "PEP", "Permiso", Boolean.FALSE, 6, 15);

        assertEquals(Boolean.FALSE, entity.getAdmiteLetras());
        assertEquals(6, entity.getLongitudMinima());
        assertEquals(15, entity.getLongitudMaxima());
    }
}
