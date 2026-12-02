package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.verificacioncorreo.response;

/**
 * H-27: estado del enlace de verificacion o activacion. {@code vigente} es {@code false} para cualquier token que no se pueda
 * usar (inexistente, vencido, ya usado, revocado o mal formado) sin distinguir el motivo; nunca incluye datos personales.
 */
public record EstadoEnlaceVerificacionResponse(boolean vigente) {
}
