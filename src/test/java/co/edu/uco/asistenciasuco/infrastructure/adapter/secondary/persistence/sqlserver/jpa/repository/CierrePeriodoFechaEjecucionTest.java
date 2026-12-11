package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * E2E F3: la fecha de ejecucion de cada acta salia siempre como "ahora" porque el valor {@code microsoft.sql.DateTimeOffset} que
 * entrega el driver no se reconocia. El driver es dependencia de ejecucion; se construye por reflexion.
 */
class CierrePeriodoFechaEjecucionTest {

    private static Object dateTimeOffset(final Timestamp instante, final int minutosDeDesfase) throws Exception {
        final Class<?> tipo = Class.forName("microsoft.sql.DateTimeOffset");
        final Method valueOf = tipo.getMethod("valueOf", Timestamp.class, int.class);
        return valueOf.invoke(null, instante, minutosDeDesfase);
    }

    @Test
    void lee_el_instante_y_el_desfase_de_un_datetimeoffset_del_driver() throws Exception {
        final Timestamp instante = Timestamp.from(OffsetDateTime.of(2026, 11, 18, 15, 30, 45, 0, ZoneOffset.UTC).toInstant());

        final OffsetDateTime leida = CierrePeriodoJpaRepository.parseOffsetDateTime(dateTimeOffset(instante, -300));

        assertEquals(instante.toInstant(), leida.toInstant());
    }

    @Test
    void un_valor_ilegible_sigue_cayendo_en_el_instante_actual() {
        final OffsetDateTime antes = OffsetDateTime.now(ZoneOffset.UTC).minusSeconds(1);

        final OffsetDateTime leida = CierrePeriodoJpaRepository.parseOffsetDateTime("no es una fecha");

        assertEquals(true, !leida.isBefore(antes));
    }
}
