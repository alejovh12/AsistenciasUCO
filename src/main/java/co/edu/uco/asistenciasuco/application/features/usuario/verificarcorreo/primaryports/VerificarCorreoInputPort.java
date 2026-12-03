package co.edu.uco.asistenciasuco.application.features.usuario.verificarcorreo.primaryports;

import co.edu.uco.asistenciasuco.application.features.usuario.verificarcorreo.primaryports.dto.VerificacionCorreoResultadoDTO;

/** IDENT-001: puerto de entrada de la verificacion publica del correo. */
public interface VerificarCorreoInputPort {

    /**
     * @param contrasena IDENT-002: contrasena que define el titular al activar una cuenta registrada por otra persona;
     *                   se ignora si la cuenta ya tiene una.
     * @return el mensaje institucional de exito y, H-55, el correo con el que el titular inicia sesion.
     */
    VerificacionCorreoResultadoDTO execute(String token, String contrasena);

    /** H-27: {@code true} si el enlace sigue vigente (no se consume); cualquier token no utilizable responde {@code false}. */
    boolean esEnlaceVigente(String token);
}
