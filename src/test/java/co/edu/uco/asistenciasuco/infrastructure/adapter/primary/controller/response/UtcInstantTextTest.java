package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** E2E P2 F-04: el frontend solo lee de 1 a 7 decimales; el instante de la base (100 ns) no debe salir con 9. */
class UtcInstantTextTest {

    private static final Pattern PATRON_FRONTEND = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d{1,7})?Z$");

    @Test
    void un_instante_de_cien_nanosegundos_sale_con_seis_decimales_y_lo_lee_el_frontend() {
        final String texto = UtcInstantText.of(Instant.parse("2026-12-14T04:59:59.9999999Z"));

        assertEquals("2026-12-14T04:59:59.999999Z", texto);
        assertTrue(PATRON_FRONTEND.matcher(texto).matches());
    }

    @Test
    void los_instantes_enteros_o_con_milisegundos_no_cambian_y_nulo_da_nulo() {
        assertEquals("2026-12-14T04:59:59Z", UtcInstantText.of(Instant.parse("2026-12-14T04:59:59Z")));
        assertEquals("2026-12-14T04:59:59.123Z", UtcInstantText.of(Instant.parse("2026-12-14T04:59:59.123Z")));
        assertNull(UtcInstantText.of(null));
    }
}
