package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Horario de las sesiones "de reserva" que crean las fixtures de integracion antes de llevarlas a la ventana viva.
 * <p>
 * DEC-072 / DEC-073 (SES_028, 2026-11-13): {@code usp_validar_sesion_mismo_dia_interno} exige que una sesion empiece y termine
 * el mismo dia en la zona institucional ({@code TIEMPO/ZONA_HORARIA_SQLSERVER}, Bogota). Las fixtures creaban la reserva en
 * "ahora + 1 h" durante 2 h, asi que entre las 21:00 y la medianoche de Bogota la sesion cruzaba de dia y todas las IT que las
 * usan fallaban segun la hora del CI. Este ayudante conserva el primer hueco libre y, si la sesion cruzaria la medianoche
 * local, la corre al primer minuto del dia siguiente (siempre hacia adelante, asi que sigue libre de solapes).
 */
public final class SesionDePruebaMismoDia {

    /** Zona institucional (equivale a {@code SA Pacific Standard Time} del parametro de la BD). */
    public static final ZoneId ZONA_INSTITUCIONAL = ZoneId.of("America/Bogota");

    private SesionDePruebaMismoDia() {
    }

    /**
     * @param inicioUtc inicio propuesto en UTC (como lo recibe el puerto con el contrato v2)
     * @param duracion  duracion de la sesion, menor a un dia
     * @return el mismo inicio si la sesion termina el mismo dia local; si no, el primer minuto del dia local siguiente, en UTC
     */
    public static LocalDateTime inicioSinCruzarMedianoche(final LocalDateTime inicioUtc, final Duration duracion) {
        Objects.requireNonNull(inicioUtc, "El inicio es obligatorio.");
        Objects.requireNonNull(duracion, "La duracion es obligatoria.");
        if (duracion.isNegative() || duracion.compareTo(Duration.ofHours(23)) > 0) {
            throw new IllegalArgumentException("La duracion de una sesion de prueba debe estar entre 0 y 23 horas.");
        }
        final ZonedDateTime inicioLocal = inicioUtc.atZone(ZoneOffset.UTC).withZoneSameInstant(ZONA_INSTITUCIONAL);
        final ZonedDateTime finLocal = inicioLocal.plus(duracion);
        if (finLocal.toLocalDate().equals(inicioLocal.toLocalDate())) {
            return inicioUtc;
        }
        return inicioLocal.toLocalDate().plusDays(1).atStartOfDay(ZONA_INSTITUCIONAL).plusMinutes(1)
                .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    /** Tope de dias que se recorren buscando un dia permitido (unos 13 meses). */
    private static final int MAXIMO_DIAS_BUSQUEDA = 400;

    /**
     * Primer inicio, igual o posterior al propuesto, en que la sesion cabe entera en la ventana horaria de un dia permitido, sin
     * cruzar la medianoche local. Siempre corre hacia adelante, asi que conserva la ausencia de solapes del inicio propuesto.
     *
     * @param inicioUtc     inicio propuesto en UTC (como lo recibe el puerto con el contrato v2)
     * @param duracion      duracion de la sesion
     * @param zona          zona institucional en la que se evaluan el dia y la ventana
     * @param ventanaInicio hora local minima de inicio (HORARIO/VENTANA_INICIO)
     * @param ventanaFin    hora local maxima de fin (HORARIO/VENTANA_FIN)
     * @param diaPermitido  dia local admitido (dentro del periodo del grupo y no festivo)
     * @return el inicio valido en UTC
     */
    public static LocalDateTime primerInicioValido(final LocalDateTime inicioUtc, final Duration duracion, final ZoneId zona,
                                                   final LocalTime ventanaInicio, final LocalTime ventanaFin,
                                                   final Predicate<LocalDate> diaPermitido) {
        Objects.requireNonNull(inicioUtc, "El inicio es obligatorio.");
        Objects.requireNonNull(duracion, "La duracion es obligatoria.");
        Objects.requireNonNull(zona, "La zona es obligatoria.");
        Objects.requireNonNull(ventanaInicio, "El inicio de la ventana es obligatorio.");
        Objects.requireNonNull(ventanaFin, "El fin de la ventana es obligatorio.");
        Objects.requireNonNull(diaPermitido, "El criterio de dia permitido es obligatorio.");
        if (duracion.isNegative() || duracion.isZero() || duracion.compareTo(Duration.between(ventanaInicio, ventanaFin)) > 0) {
            throw new IllegalArgumentException("La duracion de una sesion de prueba debe caber en la ventana horaria.");
        }
        ZonedDateTime local = inicioUtc.atZone(ZoneOffset.UTC).withZoneSameInstant(zona);
        for (int dias = 0; dias <= MAXIMO_DIAS_BUSQUEDA; dias++) {
            final LocalDate dia = local.toLocalDate();
            if (diaPermitido.test(dia)) {
                final ZonedDateTime inicio = local.toLocalTime().isBefore(ventanaInicio) ? dia.atTime(ventanaInicio).atZone(zona) : local;
                final ZonedDateTime fin = inicio.plus(duracion);
                if (fin.toLocalDate().equals(dia) && !fin.toLocalTime().isAfter(ventanaFin)) {
                    return inicio.withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
                }
            }
            local = dia.plusDays(1).atTime(ventanaInicio).atZone(zona);
        }
        throw new IllegalStateException("No hay un dia permitido para la sesion de prueba en los proximos " + MAXIMO_DIAS_BUSQUEDA + " dias.");
    }
}
