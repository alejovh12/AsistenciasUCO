package co.edu.uco.asistenciasuco.application.features.decano.exception;

import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorDefinition;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorKind;

/**
 * Errores de negocio de la gestion del coordinador por el decano. El codigo coincide con el del catalogo de
 * mensajes (DB / App Configuration), de modo que el usuario recibe el texto institucional y no uno generico.
 */
public enum CoordinadorErrorCode implements ErrorDefinition {
    COO_001("COO_001",
            "No se puede desactivar al coordinador mientras tenga un programa activo a cargo. Reasigne o desactive el programa primero.",
            ErrorKind.CONFLICT),
    /** TD-093: la persona ya es coordinador activo (antes el alta repetida respondia exito sin crear nada). */
    COO_004("COO_004", "La persona ya está registrada como coordinador.", ErrorKind.CONFLICT),
    /** TD-093: la persona ya es coordinador, pero inactivo; el alta no lo reactiva. */
    COO_005("COO_005",
            "La persona ya está registrada como coordinador, pero está inactiva. Actívala desde la lista de coordinadores.",
            ErrorKind.CONFLICT);

    private final String code;
    private final String defaultMessage;
    private final ErrorKind kind;

    CoordinadorErrorCode(final String code, final String defaultMessage, final ErrorKind kind) {
        this.code = code;
        this.defaultMessage = defaultMessage;
        this.kind = kind;
    }

    @Override
    public String code() {
        return code;
    }

    @Override
    public String defaultMessage() {
        return defaultMessage;
    }

    @Override
    public ErrorKind kind() {
        return kind;
    }
}
