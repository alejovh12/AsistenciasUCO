package co.edu.uco.asistenciasuco.application.features.tomaasistencia.common;

import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.crosscutting.exception.catalog.CommonErrorCode;

import java.util.Locale;
import java.util.Set;

/**
 * PAG-SERVIDOR lote 6: normaliza los filtros de las consultas de la toma y de la sesion antes de llegar al SP (que repite la
 * validacion). Busqueda: sin espacios sobrantes, vacia = sin filtro, hasta {@value #LONGITUD_MAXIMA_BUSQUEDA} caracteres.
 */
public final class FiltrosConsultaToma {

    public static final int LONGITUD_MAXIMA_BUSQUEDA = 100;
    public static final Set<String> ESTADOS = Set.of("TODOS", "AN", "SJC", "EX", "SIN", "POR_VALIDAR");
    public static final Set<String> ACCIONES_MASIVAS = Set.of("PRESENTES", "FALTANTES");

    private FiltrosConsultaToma() {
    }

    public static String busqueda(final String busqueda) {
        if (busqueda == null || busqueda.isBlank()) {
            return null;
        }
        final String limpia = busqueda.strip();
        if (limpia.length() > LONGITUD_MAXIMA_BUSQUEDA) {
            throw new ValidationException(CommonErrorCode.VALIDATION_ERROR.code(),
                    "La busqueda admite hasta " + LONGITUD_MAXIMA_BUSQUEDA + " caracteres.");
        }
        return limpia;
    }

    /** Nulo o vacio = todos; otro valor fuera de {@link #ESTADOS}: error de validacion. */
    public static String estado(final String estado) {
        if (estado == null || estado.isBlank()) {
            return null;
        }
        final String normalizado = estado.strip().toUpperCase(Locale.ROOT);
        if (!ESTADOS.contains(normalizado)) {
            throw new ValidationException(CommonErrorCode.VALIDATION_ERROR.code(),
                    "El estado debe ser TODOS, AN, SJC, EX, SIN o POR_VALIDAR.");
        }
        return normalizado;
    }

    public static String accionMasiva(final String accion) {
        final String normalizada = accion == null ? "" : accion.strip().toUpperCase(Locale.ROOT);
        if (!ACCIONES_MASIVAS.contains(normalizada)) {
            throw new ValidationException(CommonErrorCode.VALIDATION_ERROR.code(),
                    "La accion debe ser PRESENTES o FALTANTES.");
        }
        return normalizada;
    }
}
