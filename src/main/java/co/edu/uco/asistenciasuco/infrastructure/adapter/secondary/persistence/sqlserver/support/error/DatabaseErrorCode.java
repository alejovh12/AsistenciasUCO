package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error;

import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorDefinition;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorKind;

public enum DatabaseErrorCode implements ErrorDefinition {
    DATABASE_OPERATION_ERROR("DATABASE_OPERATION_ERROR", Mensajes.ERROR_INTERNO_SOPORTE, ErrorKind.TECHNICAL),
    FEATURE_UNAVAILABLE("FEATURE_UNAVAILABLE", "La operacion solicitada no esta soportada.", ErrorKind.BUSINESS),
    ERR_DB_CANONICAL_CONTRACT("ERR_DB_CANONICAL_CONTRACT", Mensajes.ERROR_INTERNO_SOPORTE, ErrorKind.TECHNICAL),
    ERR_DB_CATALOG_INCONSISTENT("ERR_DB_CATALOG_INCONSISTENT", Mensajes.ERROR_INTERNO_SOPORTE, ErrorKind.TECHNICAL),
    ERR_DB_UNCLASSIFIED("ERR_DB_UNCLASSIFIED", Mensajes.ERROR_INTERNO_SOPORTE, ErrorKind.TECHNICAL),
    /** TD-007: SYS_001, error nativo de SQL Server atrapado por un SP publico (el detalle va solo al log). */
    ERR_DB_SYSTEM_ERROR("ERR_DB_SYSTEM_ERROR", Mensajes.ERROR_INTERNO_SOPORTE, ErrorKind.TECHNICAL),
    /** TD-007: rechazos tecnicos conocidos de la BD (ALR_002, ERR_CAPACIDAD_GRUPO_INVALIDA). */
    ERR_DB_TECHNICAL_REJECTION("ERR_DB_TECHNICAL_REJECTION", Mensajes.ERROR_INTERNO_SOPORTE, ErrorKind.TECHNICAL),
    /** TD-007: error nativo de configuracion (9820, zona horaria invalida) en un SP de lectura. */
    ERR_DB_NATIVE_CONFIGURATION("ERR_DB_NATIVE_CONFIGURATION", Mensajes.ERROR_INTERNO_SOPORTE, ErrorKind.TECHNICAL),
    /** DEUDA-001 P1: el soporte esta adjuntado o no vencio el plazo de depuracion; el texto institucional sale del catalogo (ARC_007). */
    ARC_007("ARC_007", "El soporte no se puede depurar: está adjuntado a una solicitud o aún no venció el plazo.", ErrorKind.CONFLICT),
    /** DEUDA-001 P2: la sesion cambio mientras se clasificaba su procedencia temporal (SES_032). */
    SES_032("SES_032", "La sesión cambió mientras se clasificaba su procedencia. Vuelve a intentarlo.", ErrorKind.CONFLICT),
    /** DEUDA-001 P2: no se modifica el horario de la sesion sin indicar su procedencia temporal (SES_033). */
    SES_033("SES_033", "No se puede modificar el horario de la sesión sin indicar su procedencia temporal.", ErrorKind.VALIDATION);

    private final String code;
    private final String defaultMessage;
    private final ErrorKind kind;

    DatabaseErrorCode(final String code, final String defaultMessage, final ErrorKind kind) {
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

    private static final class Mensajes {
        static final String ERROR_INTERNO_SOPORTE = "Ocurrio un error interno. Utilice el codigo de seguimiento para soporte.";
    }
}
