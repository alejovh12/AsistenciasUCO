package co.edu.uco.asistenciasuco.application.features.usuario.verificarcorreo.primaryports.dto;

/**
 * Resultado de una verificacion o activacion exitosa. H-55: {@code correoAcceso} es el correo con el que el titular inicia sesion;
 * solo existe cuando el token era valido y la cuenta quedo habilitada (los rechazos viajan como excepcion y nunca lo llevan).
 */
public record VerificacionCorreoResultadoDTO(String mensaje, String correoAcceso) {
}
