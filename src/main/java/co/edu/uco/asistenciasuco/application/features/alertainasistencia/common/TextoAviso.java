package co.edu.uco.asistenciasuco.application.features.alertainasistencia.common;

import java.math.BigDecimal;
import java.util.Locale;

/** Textos comunes de los avisos de inasistencia, cancelacion y retiro (PB-06). */
public final class TextoAviso {

    private static final Locale ESPANOL = Locale.of("es", "CO");

    private TextoAviso() {
    }

    /** "G01 de Bases"; si el nombre del grupo ya trae la asignatura ("Grupo 02 - Bases") se deja tal cual. */
    public static String grupoConAsignatura(final String grupo, final String asignatura) {
        final String nombreGrupo = grupo == null ? "" : grupo;
        final String nombreAsignatura = asignatura == null ? "" : asignatura;
        if (nombreGrupo.isBlank()) {
            return nombreAsignatura;
        }
        return nombreGrupo.toLowerCase(ESPANOL).contains(nombreAsignatura.toLowerCase(ESPANOL))
                ? nombreGrupo
                : nombreGrupo + " de " + nombreAsignatura;
    }

    /** Porcentaje como en pantalla: coma decimal y sin ceros sobrantes (18.18 -> "18,18", 20.00 -> "20"). */
    public static String porcentaje(final BigDecimal valor) {
        return valor == null ? "" : valor.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
