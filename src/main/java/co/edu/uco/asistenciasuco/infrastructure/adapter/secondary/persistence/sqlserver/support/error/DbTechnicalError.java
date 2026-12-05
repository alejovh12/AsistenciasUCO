package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Canal técnico machine-readable publicado por los SP de negocio. */
record DbTechnicalError(String codigo, String detalle) {

    private static final Pattern FORMATO = Pattern.compile("^DBCODE=([A-Z0-9_]+)\\|(.*)$", Pattern.DOTALL);

    private static final Pattern NUMERO_NATIVO = Pattern.compile(
            "^\\[CORRELATION_ID=[^\\]]*\\](?:\\[[A-Z_]+=[^\\]]*\\])*?\\[NUMBER=(\\d{1,9})\\]");

    static Optional<DbTechnicalError> parse(final String message) {
        if (message == null) {
            return Optional.empty();
        }
        final Matcher matcher = FORMATO.matcher(message);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        return Optional.of(new DbTechnicalError(matcher.group(1), matcher.group(2)));
    }

    /**
     * Numero de error nativo de SQL Server que {@code ufn_obtener_detalle_error} publica como campo estructurado
     * {@code [NUMBER=n]} justo despues de los campos de cabecera (nunca dentro de {@code [MESSAGE=...]}).
     */
    OptionalInt numeroNativo() {
        final Matcher matcher = NUMERO_NATIVO.matcher(detalle);
        return matcher.find() ? OptionalInt.of(Integer.parseInt(matcher.group(1))) : OptionalInt.empty();
    }

    static boolean hasDbCodeMarker(final String message) {
        return message != null && message.startsWith("DBCODE");
    }
}
