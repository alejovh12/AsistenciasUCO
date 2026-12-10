package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * E2E P2 F-04: texto ISO-8601 UTC de un instante con a lo sumo 6 decimales. {@link Instant#toString()} imprime 9 decimales cuando la base de datos
 * entrega 100 ns (p. ej. {@code 23:59:59.9999999}) y el parser del frontend solo admite de 1 a 7; se recorta a microsegundos, que el reloj institucional
 * no distingue del valor original.
 */
public final class UtcInstantText {

    private UtcInstantText() {
    }

    public static String of(final Instant instante) {
        return instante == null ? null : instante.truncatedTo(ChronoUnit.MICROS).toString();
    }
}
