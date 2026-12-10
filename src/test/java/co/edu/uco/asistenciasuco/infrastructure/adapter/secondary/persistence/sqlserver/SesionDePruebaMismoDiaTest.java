package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Ayudante de las fixtures de integracion frente a SES_028 (sesion en un solo dia de Bogota). */
class SesionDePruebaMismoDiaTest {

    private static final Duration DOS_HORAS = Duration.ofHours(2);

    @ParameterizedTest(name = "{0} UTC + 2 h no cruza la medianoche de Bogota")
    @CsvSource({
            "2026-11-16T00:43",   // 19:43 en Bogota (el CI que paso)
            "2026-11-16T02:59",   // 21:59 -> termina 23:59
            "2026-11-16T05:30",   // 00:30 del dia siguiente en Bogota
            "2026-11-16T13:00"    // 08:00 en Bogota
    })
    void conserva_el_inicio_cuando_la_sesion_termina_el_mismo_dia(final LocalDateTime inicioUtc) {
        assertEquals(inicioUtc, SesionDePruebaMismoDia.inicioSinCruzarMedianoche(inicioUtc, DOS_HORAS));
    }

    @ParameterizedTest(name = "{0} UTC + 2 h cruza y pasa a {1} UTC")
    @CsvSource({
            "2026-11-16T03:18, 2026-11-16T05:01",   // 22:18 en Bogota (hora del CI que fallo + 1 h)
            "2026-11-16T03:00, 2026-11-16T05:01",   // 22:00 -> terminaria justo a medianoche (otro dia)
            "2026-11-16T04:59, 2026-11-16T05:01"    // 23:59
    })
    void corre_la_sesion_al_dia_siguiente_cuando_cruzaria_la_medianoche(final LocalDateTime inicioUtc,
                                                                         final LocalDateTime esperadoUtc) {
        final LocalDateTime ajustado = SesionDePruebaMismoDia.inicioSinCruzarMedianoche(inicioUtc, DOS_HORAS);

        assertEquals(esperadoUtc, ajustado);
        assertEquals(
                ajustado.atZone(ZoneOffset.UTC).withZoneSameInstant(SesionDePruebaMismoDia.ZONA_INSTITUCIONAL).toLocalDate(),
                ajustado.plus(DOS_HORAS).atZone(ZoneOffset.UTC).withZoneSameInstant(SesionDePruebaMismoDia.ZONA_INSTITUCIONAL)
                        .toLocalDate(),
                "la sesion ajustada empieza y termina el mismo dia local");
    }

    @Test
    void rechaza_duraciones_que_no_caben_en_un_dia() {
        final var localDateTime2 = LocalDateTime.of(2026, 11, 16, 13, 0);
        final var duration2 = Duration.ofHours(24);
        assertThrows(IllegalArgumentException.class,
                () -> SesionDePruebaMismoDia.inicioSinCruzarMedianoche(localDateTime2, duration2));
        final var localDateTime = LocalDateTime.of(2026, 11, 16, 13, 0);
        final var duration = Duration.ofHours(-1);
        assertThrows(IllegalArgumentException.class,
                () -> SesionDePruebaMismoDia.inicioSinCruzarMedianoche(localDateTime, duration));
    }

    // ------------------------------------------------------------------ E2E P2: periodo, festivo y ventana 06:00-22:00

    private static final LocalTime SEIS = LocalTime.of(6, 0);
    private static final LocalTime VEINTIDOS = LocalTime.of(22, 0);
    private static final Predicate<LocalDate> CUALQUIER_DIA = dia -> true;

    private static LocalDateTime primerInicio(final LocalDateTime inicioUtc, final Predicate<LocalDate> diaPermitido) {
        return SesionDePruebaMismoDia.primerInicioValido(inicioUtc, DOS_HORAS, SesionDePruebaMismoDia.ZONA_INSTITUCIONAL,
                SEIS, VEINTIDOS, diaPermitido);
    }

    @ParameterizedTest(name = "{0} UTC + 2 h cabe en la ventana y se conserva")
    @CsvSource({
            "2026-11-16T11:00",   // 06:00 en Bogota, borde inicial
            "2026-11-16T18:30",   // 13:30
            "2026-11-17T01:00"    // 20:00 -> termina 22:00, borde final
    })
    void conserva_el_inicio_que_cabe_en_la_ventana_de_un_dia_permitido(final LocalDateTime inicioUtc) {
        assertEquals(inicioUtc, primerInicio(inicioUtc, CUALQUIER_DIA));
    }

    @ParameterizedTest(name = "{0} UTC + 2 h pasa a {1} UTC")
    @CsvSource({
            "2026-11-16T08:00, 2026-11-16T11:00",   // 03:00 en Bogota -> 06:00 del mismo dia
            "2026-11-17T01:01, 2026-11-17T11:00",   // 20:01 terminaria 22:01 -> 06:00 del dia siguiente
            "2026-11-17T04:30, 2026-11-17T11:00"    // 23:30 cruzaria la medianoche -> 06:00 del dia siguiente
    })
    void corre_la_sesion_a_la_ventana_siguiente(final LocalDateTime inicioUtc, final LocalDateTime esperadoUtc) {
        assertEquals(esperadoUtc, primerInicio(inicioUtc, CUALQUIER_DIA));
    }

    @Test
    void salta_los_dias_no_permitidos_como_festivos_o_fuera_del_periodo() {
        final Set<LocalDate> festivos = Set.of(LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 9));
        // 2026-12-08 10:00 en Bogota es festivo y el 9 tambien: la sesion pasa al 10 a las 06:00 (11:00 UTC).
        assertEquals(LocalDateTime.of(2026, 12, 10, 11, 0),
                primerInicio(LocalDateTime.of(2026, 12, 8, 15, 0), dia -> !festivos.contains(dia)));
    }

    @Test
    void falla_si_no_hay_dia_permitido_o_la_duracion_no_cabe_en_la_ventana() {
        final LocalDateTime inicio = LocalDateTime.of(2026, 11, 16, 13, 0);
        final Predicate<LocalDate> ningunDia = dia -> false;
        assertThrows(IllegalStateException.class, () -> primerInicio(inicio, ningunDia));
        final Duration diecisieteHoras = Duration.ofHours(17);
        assertThrows(IllegalArgumentException.class, () -> SesionDePruebaMismoDia.primerInicioValido(
                inicio, diecisieteHoras, SesionDePruebaMismoDia.ZONA_INSTITUCIONAL, SEIS, VEINTIDOS, CUALQUIER_DIA));
        final Duration cero = Duration.ZERO;
        assertThrows(IllegalArgumentException.class, () -> SesionDePruebaMismoDia.primerInicioValido(
                inicio, cero, SesionDePruebaMismoDia.ZONA_INSTITUCIONAL, SEIS, VEINTIDOS, CUALQUIER_DIA));
    }
}
