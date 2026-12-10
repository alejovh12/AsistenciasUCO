package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver;

import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Reglas de calendario de un grupo, leidas de la BD, para que las IT creen o reprogramen sesiones validas (E2E P2, 2026-12-10,
 * migracion 116, {@code usp_validar_sesion_calendario_interno}):
 * <ul>
 *     <li>SES_035: la fecha local de inicio cae dentro del periodo academico del grupo;</li>
 *     <li>SES_036: la fecha local no es un festivo activo;</li>
 *     <li>HOR_008: la sesion cabe en la ventana {@code HORARIO/VENTANA_INICIO..VENTANA_FIN} de la zona institucional.</li>
 * </ul>
 * Las IT elegian dias a 300-600 dias o a 400 dias con una hora fija; con estas reglas esa fecha puede quedar fuera del periodo (la
 * fixture de BD lo amplia a hoy + 401 dias) o la hora fuera de la ventana. Esta clase solo lee vistas y parametros; no escribe.
 */
public final class CalendarioDeGrupoDePrueba {

    private final ZoneId zona;
    private final LocalTime ventanaInicio;
    private final LocalTime ventanaFin;
    private final LocalDate inicioPeriodo;
    private final LocalDate finPeriodo;
    private final Set<LocalDate> festivos;
    private final LocalDate ultimoDiaConSesionDelDocente;

    private CalendarioDeGrupoDePrueba(final ZoneId zona, final LocalTime ventanaInicio, final LocalTime ventanaFin,
                                      final LocalDate inicioPeriodo, final LocalDate finPeriodo, final Set<LocalDate> festivos,
                                      final LocalDate ultimoDiaConSesionDelDocente) {
        this.zona = zona;
        this.ventanaInicio = ventanaInicio;
        this.ventanaFin = ventanaFin;
        this.inicioPeriodo = inicioPeriodo;
        this.finPeriodo = finPeriodo;
        this.festivos = festivos;
        this.ultimoDiaConSesionDelDocente = ultimoDiaConSesionDelDocente;
    }

    /** Lee zona, ventana, periodo del grupo, festivos activos y el ultimo dia con sesiones del docente titular. */
    public static CalendarioDeGrupoDePrueba de(final JdbcTemplate jdbc, final UUID grupo) {
        Objects.requireNonNull(jdbc, "El JdbcTemplate es obligatorio.");
        Objects.requireNonNull(grupo, "El grupo es obligatorio.");
        final ZoneId zona = ZoneId.of(parametro(jdbc, "TIEMPO", "ZONA_HORARIA_IANA"));
        final LocalTime ventanaInicio = LocalTime.parse(parametro(jdbc, "HORARIO", "VENTANA_INICIO"));
        final LocalTime ventanaFin = LocalTime.parse(parametro(jdbc, "HORARIO", "VENTANA_FIN"));
        final List<LocalDate[]> periodo = jdbc.query("""
                SELECT pa.fechaInicio, pa.fechaFin
                FROM dbo.uv_grupo_registro g
                INNER JOIN dbo.uv_periodo_academico_fechas pa ON pa.id = g.idPeriodoAcademico
                WHERE g.id = ?""",
                (rs, n) -> new LocalDate[]{rs.getDate(1).toLocalDate(), rs.getDate(2).toLocalDate()}, grupo.toString());
        if (periodo.isEmpty()) {
            throw new AssertionError("El grupo " + grupo + " no tiene periodo academico.");
        }
        final Set<LocalDate> festivos = new HashSet<>(jdbc.query(
                "SELECT fecha FROM dbo.uv_dia_festivo WHERE estaActivo = 1",
                (rs, n) -> rs.getDate(1).toLocalDate()));
        // Sesiones del docente en cualquier grupo (SES_017 cruza grupos del mismo docente). Hay valores locales (v1) y UTC (v2):
        // la fecha guardada mas un dia queda despues de la ultima sesion en ambos casos.
        final List<Timestamp> ultimo = jdbc.query("""
                SELECT MAX(s.fechaHoraFin) FROM dbo.Sesion s INNER JOIN dbo.Grupo g ON g.id = s.grupo
                WHERE g.docente = (SELECT docente FROM dbo.Grupo WHERE id = ?)""",
                (rs, n) -> rs.getTimestamp(1), grupo.toString());
        final LocalDate ultimoDia = ultimo.isEmpty() || ultimo.getFirst() == null ? null : ultimo.getFirst().toLocalDateTime().toLocalDate();
        return new CalendarioDeGrupoDePrueba(zona, ventanaInicio, ventanaFin, periodo.getFirst()[0], periodo.getFirst()[1], festivos, ultimoDia);
    }

    private static String parametro(final JdbcTemplate jdbc, final String grupo, final String clave) {
        final List<String> valores = jdbc.query("SELECT valor FROM dbo.uv_parametro WHERE grupo = ? AND clave = ?",
                (rs, n) -> rs.getString(1), grupo, clave);
        if (valores.isEmpty() || valores.getFirst() == null || valores.getFirst().isBlank()) {
            throw new AssertionError("Falta el parametro " + grupo + "/" + clave + " en la BD de integracion.");
        }
        return valores.getFirst().trim();
    }

    public ZoneId zona() {
        return zona;
    }

    /** Dia local en que se puede programar una sesion: dentro del periodo del grupo y no festivo. */
    public boolean diaPermitido(final LocalDate dia) {
        return !dia.isBefore(inicioPeriodo) && !dia.isAfter(finPeriodo) && !festivos.contains(dia);
    }

    /** Primer inicio UTC, igual o posterior a {@code minimoUtc}, que cumple periodo, festivo, ventana y mismo dia local. */
    public LocalDateTime primerInicioUtcValido(final LocalDateTime minimoUtc, final Duration duracion) {
        return SesionDePruebaMismoDia.primerInicioValido(minimoUtc, duracion, zona, ventanaInicio, ventanaFin, this::diaPermitido);
    }

    /**
     * Inicio local (zona institucional) libre de las sesiones existentes del docente: un dia permitido posterior a manana y al
     * ultimo dia con sesiones del docente, a una hora en punto en que la sesion cabe en la ventana. Con {@code random} nulo
     * devuelve el primero (determinista); con un {@link Random}, uno al azar (pruebas que crean varias sesiones).
     */
    public ZonedDateTime inicioLibre(final Duration duracion, final Random random) {
        Objects.requireNonNull(duracion, "La duracion es obligatoria.");
        final LocalDate manana = LocalDate.now(zona).plusDays(1);
        final LocalDate desde = ultimoDiaConSesionDelDocente == null || ultimoDiaConSesionDelDocente.plusDays(1).isBefore(manana)
                ? manana : ultimoDiaConSesionDelDocente.plusDays(2);
        final List<LocalDate> dias = desde.datesUntil(finPeriodo.plusDays(1)).filter(this::diaPermitido).toList();
        final long horas = Duration.between(ventanaInicio, ventanaFin).minus(duracion).toHours();
        if (dias.isEmpty() || horas < 0) {
            throw new AssertionError("No hay dias libres en el periodo del grupo (" + inicioPeriodo + " a " + finPeriodo + ") despues de "
                    + desde + " para una sesion de " + duracion + " en la ventana " + ventanaInicio + "-" + ventanaFin + ".");
        }
        final LocalDate dia = random == null ? dias.getFirst() : dias.get(random.nextInt(dias.size()));
        final long hora = random == null ? 0 : random.nextLong(horas + 1);
        return dia.atTime(ventanaInicio.plusHours(hora)).atZone(zona);
    }
}
