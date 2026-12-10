package co.edu.uco.asistenciasuco.application.features.admin.exception;

import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorDefinition;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorKind;

/**
 * F-ADM-S05: errores de negocio de la gestion de facultades por el administrador.
 */
public enum FacultadErrorCode implements ErrorDefinition {
    FAC_002("FAC_002", "El decano seleccionado ya es titular de otra facultad activa.", ErrorKind.CONFLICT),
    // E2E P1 (migracion 112 de BD): el alta de un decano no desplaza al titular activo; no se inactiva una facultad con programas activos.
    FAC_003("FAC_003", "La facultad ya tiene un decano titular activo. Para cambiarlo, edita la facultad.", ErrorKind.CONFLICT),
    FAC_004("FAC_004", "No se puede inactivar la facultad porque tiene programas activos. Inactiva primero sus programas.",
            ErrorKind.CONFLICT);

    private final String code;
    private final String defaultMessage;
    private final ErrorKind kind;

    FacultadErrorCode(final String code, final String defaultMessage, final ErrorKind kind) {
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
