package co.edu.uco.asistenciasuco.application.features.usuario.verificarcorreo.usecase.domain;

/** Resultado de una verificacion o activacion exitosa: mensaje institucional y, H-55, el correo con el que el titular inicia sesion. */
public record VerificacionCorreoResultado(String mensaje, String correoAcceso) {
}
