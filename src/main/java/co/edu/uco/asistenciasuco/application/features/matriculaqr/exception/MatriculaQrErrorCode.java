package co.edu.uco.asistenciasuco.application.features.matriculaqr.exception;

import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorDefinition;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorKind;

/**
 * HU176B: codigos de error de la matricula por QR/PIN. Los mensajes por defecto respaldan los textos del catalogo
 * ({@code MQR_001..MQR_010}). MQR_001 es el mismo para cualquier token invalido (no revela si existio, vencio o se cerro).
 * MQR_003 (limite de intentos, 429) lo emite el filtro publico con su codigo propio y no es una excepcion de aplicacion.
 * MQR_005 ya no se emite en el alta publica (H-40: respuesta neutra ante una cuenta existente); se conserva por compatibilidad del catalogo.
 */
public enum MatriculaQrErrorCode implements ErrorDefinition {
    MQR_001("MQR_001", "El código de matrícula no es válido o ya no está disponible. Solicítale al docente uno nuevo.", ErrorKind.NOT_FOUND),
    MQR_002("MQR_002", "La matrícula por código solo está disponible desde la red Wi-Fi del campus UCO.", ErrorKind.FORBIDDEN),
    // E2E P2 (ola 2b): limite de intentos por IP que aplica el filtro publico (429); antes salia con el codigo generico de seguridad.
    MQR_003("MQR_003", "Demasiados intentos. Espera un momento antes de volver a intentarlo.", ErrorKind.TOO_MANY_REQUESTS),
    MQR_004("MQR_004", "Ya estás matriculado en este grupo.", ErrorKind.CONFLICT),
    MQR_005("MQR_005", "Ya tienes una cuenta registrada. Inicia sesión para completar tu matrícula.", ErrorKind.CONFLICT),
    MQR_006("MQR_006", "No fue posible generar un código único. Inténtalo de nuevo.", ErrorKind.CONFLICT),
    MQR_007("MQR_007", "Debes indicar el código QR o el PIN, pero no ambos.", ErrorKind.VALIDATION),
    // DEC-078: grupo compartido por varios programas y el estudiante no eligio el suyo; el frontend muestra el selector con los
    // programasElegibles que entrega la validacion publica del token y reenvia con idPrograma.
    MQR_008("MQR_008", "Este grupo lo comparten varios programas: elige el programa al que perteneces para matricularte.", ErrorKind.CONFLICT),
    // H-65: el administrador apago MATRICULA_QR/HABILITADA (o el parametro no existe, fail-closed): ya no es un 404 de recurso.
    MQR_009("MQR_009", "La matrícula por código está deshabilitada por la institución.", ErrorKind.FORBIDDEN),
    // E2E-C H-41: el estudiante autenticado agoto los intentos con un codigo de matricula invalido; el marcador {} lleva la espera ("10 minutos").
    MQR_010("MQR_010", "Superaste el número de intentos permitidos con un código de matrícula inválido. Inténtalo de nuevo en {}.", ErrorKind.TOO_MANY_REQUESTS);

    private final String code;
    private final String defaultMessage;
    private final ErrorKind kind;

    MatriculaQrErrorCode(final String code, final String defaultMessage, final ErrorKind kind) {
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
