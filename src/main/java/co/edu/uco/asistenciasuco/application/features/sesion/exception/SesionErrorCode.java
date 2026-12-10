package co.edu.uco.asistenciasuco.application.features.sesion.exception;

import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorDefinition;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorKind;

public enum SesionErrorCode implements ErrorDefinition {
    ERR_SESION_NO_EXISTE("ERR_SESION_NO_EXISTE", "La sesión de clase no existe o no está abierta.", ErrorKind.NOT_FOUND),
    ERR_SESION_REQUERIDA("ERR_SESION_REQUERIDA", "La sesión es obligatoria.", ErrorKind.VALIDATION),
    ERR_NOMBRE_SESION_REQUERIDO("ERR_NOMBRE_SESION_REQUERIDO", "El nombre de la sesión es obligatorio.", ErrorKind.VALIDATION),
    ERR_NOMBRE_SESION_LONGITUD_INVALIDA("ERR_NOMBRE_SESION_LONGITUD_INVALIDA", "El nombre de la sesión debe tener entre 1 y 50 caracteres.", ErrorKind.VALIDATION),
    ERR_DOCENTE_REQUERIDO("ERR_DOCENTE_REQUERIDO", "El docente es obligatorio.", ErrorKind.VALIDATION),
    ERR_RANGO_FECHAS_SESION_INVALIDO("ERR_RANGO_FECHAS_SESION_INVALIDO", "El rango de fechas de la sesión no es válido.", ErrorKind.VALIDATION),
    ERR_OBSERVACION_CIERRE_REQUERIDA("ERR_OBSERVACION_CIERRE_REQUERIDA", "La observación de cierre es obligatoria.", ErrorKind.VALIDATION),
    ERR_OBSERVACION_CIERRE_LONGITUD_INVALIDA("ERR_OBSERVACION_CIERRE_LONGITUD_INVALIDA", "La observación de cierre debe tener entre 10 y 250 caracteres.", ErrorKind.VALIDATION),
    // CULM-001 B.1 (HU047): cancelacion de sesion por el docente titular. Codigos de la DB expuestos tal cual.
    SES_011("SES_011", "La sesión ya estaba cancelada.", ErrorKind.CONFLICT),
    SES_012("SES_012", "No es posible cancelar una sesión que ya tiene asistencia registrada.", ErrorKind.CONFLICT),
    SES_013("SES_013", "El motivo de cancelación debe tener entre 10 y 500 caracteres.", ErrorKind.VALIDATION),
    SES_016("SES_016", "La sesión ya terminó y tiene asistencia registrada; no se puede cancelar. Las correcciones se hacen por reclamo.", ErrorKind.CONFLICT),
    // CULM-001 / DEC-064 (HU047): cancelacion de una sesion manual por el coordinador. Codigos de la DB expuestos tal cual.
    SES_018("SES_018", "Solo las sesiones creadas manualmente por el docente pueden ser canceladas por el coordinador.", ErrorKind.CONFLICT),
    SES_019("SES_019", "El motivo de cancelación no es válido.", ErrorKind.VALIDATION),
    SES_021("SES_021", "La observación supera el máximo de caracteres permitido.", ErrorKind.VALIDATION),
    // DEC-065 (2): solicitud de sesion extraordinaria con aval del coordinador. Codigos de la DB expuestos tal cual.
    SES_023("SES_023", "La sesión está pendiente de aprobación del coordinador.", ErrorKind.CONFLICT),
    SES_024("SES_024", "La solicitud ya fue resuelta.", ErrorKind.CONFLICT),
    SES_025("SES_025", "La sesión no tiene una solicitud de aprobación.", ErrorKind.CONFLICT),
    // CULM-001 A.2-10: sesion solapada en el grupo o con otro grupo del docente. 400 (el OpenAPI de las sesiones declara 400)
    // con su codigo de catalogo para que el usuario reciba el texto institucional; este es el texto de contingencia.
    SES_017("SES_017", "La sesión se cruza con otra sesión del grupo o del docente en ese horario.", ErrorKind.VALIDATION),
    /** DEC-072/DEC-073: la sesión empieza y termina el mismo día en la zona institucional (la base de datos lo valida). */
    SES_028("SES_028", "La sesión debe terminar el mismo día en que empieza; no puede pasar de la medianoche.", ErrorKind.VALIDATION),
    /** E2E H-02 (migracion 78): no se solicita ni se crea una sesión cuyo inicio ya pasó (la base de datos lo valida). */
    SES_029("SES_029", "La sesión debe empezar en una fecha y hora futuras; no se puede programar ni mover una sesión a un momento que ya pasó.", ErrorKind.VALIDATION),
    /** E2E H-21 (migracion 78): duración superior a SESION/DURACION_MAXIMA_HORAS; el texto vigente viene del catálogo con el máximo. */
    SES_030("SES_030", "La sesión no puede durar más de {} horas.", ErrorKind.VALIDATION),
    /** E2E H-02 (migracion 78): la solicitud pendiente ya venció y el coordinador no puede aprobarla. */
    SES_031("SES_031", "La solicitud venció porque la sesión ya empezó; el docente debe solicitar una nueva fecha.", ErrorKind.CONFLICT),
    /** E2E P2 (V2B-135, migracion 116): una sesión en curso o con tomas no cambia de horario. */
    SES_034("SES_034", "No se puede ajustar una sesión que está en curso o que ya tiene tomas de asistencia.", ErrorKind.CONFLICT),
    /** E2E P2 (V2B-133/V2B-093): la sesión debe quedar dentro del período del grupo; el texto vigente viene del catálogo con las fechas. */
    SES_035("SES_035", "La sesión debe quedar dentro de las fechas del período académico del grupo.", ErrorKind.VALIDATION),
    /** E2E P2 (ola 4 F-05): no se programan clases en un día festivo; el texto vigente viene del catálogo con la fecha y el festivo. */
    SES_036("SES_036", "No se programan clases en un día festivo.", ErrorKind.VALIDATION),
    /** E2E P2 (ola 4 F-07): duración mínima igual a la de las franjas; el texto vigente viene del catálogo con los minutos. */
    SES_037("SES_037", "La sesión no alcanza la duración mínima.", ErrorKind.VALIDATION),
    /** E2E P2 (V2B-134): una sesión cancelada no se ajusta. */
    SES_038("SES_038", "La sesión está cancelada; no se puede ajustar su horario.", ErrorKind.CONFLICT);

    private final String code;
    private final String defaultMessage;
    private final ErrorKind kind;

    SesionErrorCode(final String code, final String defaultMessage, final ErrorKind kind) {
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
