package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.verificacioncorreo.response;

/**
 * Respuesta de {@code POST /api/v1/public/verificar-correo} con un token valido. {@code mensaje} viene del catalogo de mensajes y
 * {@code correoAcceso} (H-55) es el correo con el que el titular inicia sesion; los errores nunca lo incluyen.
 */
public record VerificacionCorreoResponse(String mensaje, String correoAcceso) {
}
