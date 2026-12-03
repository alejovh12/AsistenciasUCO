package co.edu.uco.asistenciasuco.application.features.usuario.verificarcorreo.usecase;

import co.edu.uco.asistenciasuco.application.features.usuario.verificarcorreo.primaryports.dto.VerificacionCorreoResultadoDTO;

/**
 * IDENT-001: verifica el correo de un usuario con el token de un solo uso recibido por correo. IDENT-002: si la cuenta
 * fue registrada por otra persona (sin contrasena), la activacion exige la contrasena que define su titular.
 */
public interface VerificarCorreoUseCase {

    /**
     * @return el mensaje institucional de exito que se muestra al usuario y, H-55, el correo de acceso de la cuenta activada.
     * @throws co.edu.uco.asistenciasuco.application.exception.validation.ValidationException con el mismo mensaje para
     *         cualquier token invalido.
     */
    VerificacionCorreoResultadoDTO execute(String token, String contrasena);

    /**
     * H-27: indica si el enlace sigue siendo utilizable, sin consumir el token ni tocar el proveedor de identidad. Un token
     * ausente, con formato incorrecto, desconocido, vencido, usado o revocado responde igual ({@code false}); nunca lanza.
     */
    boolean esEnlaceVigente(String token);
}
