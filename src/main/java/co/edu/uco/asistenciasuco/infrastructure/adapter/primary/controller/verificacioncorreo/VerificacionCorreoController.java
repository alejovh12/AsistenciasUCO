package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.verificacioncorreo;

import co.edu.uco.asistenciasuco.application.features.usuario.verificarcorreo.primaryports.VerificarCorreoInputPort;
import co.edu.uco.asistenciasuco.application.features.usuario.verificarcorreo.primaryports.dto.VerificacionCorreoResultadoDTO;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiDataResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.verificacioncorreo.request.VerificarCorreoRequest;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.verificacioncorreo.response.EstadoEnlaceVerificacionResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.verificacioncorreo.response.VerificacionCorreoResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/**
 * IDENT-001: verificacion publica del correo. Es la unica ruta publica nueva (sin comodin {@code /public/**}); su
 * credencial es el token de un solo uso del enlace. La respuesta de un token invalido nunca incluye datos personales (H-55: solo la activacion exitosa devuelve {@code correoAcceso}) y cualquier token invalido
 * responde exactamente igual (el formato se valida en Application para no distinguir casos).
 */
@RestController
@RequestMapping("/api/v1/public/verificar-correo")
public final class VerificacionCorreoController {

    private final VerificarCorreoInputPort verificarCorreoInputPort;

    public VerificacionCorreoController(final VerificarCorreoInputPort verificarCorreoInputPort) {
        this.verificarCorreoInputPort = Objects.requireNonNull(verificarCorreoInputPort, "VerificarCorreoInputPort es obligatorio.");
    }

    @PostMapping
    public ResponseEntity<ApiDataResponse<VerificacionCorreoResponse>> verificar(
            @Valid @RequestBody(required = false) final VerificarCorreoRequest request) {
        final VerificacionCorreoResultadoDTO resultado = verificarCorreoInputPort.execute(
                request == null ? null : request.getToken(),
                request == null ? null : request.getPassword());
        return ResponseEntity.ok(new ApiDataResponse<>(true,
                new VerificacionCorreoResponse(resultado.mensaje(), resultado.correoAcceso())));
    }

    /**
     * H-27: consulta si el enlace sigue vigente sin consumirlo, para que la pagina no muestre el formulario de un enlace ya
     * usado. POST (no GET) para que el token viaje en el cuerpo y no en la URL ni en {@code Referer}.
     */
    @PostMapping("/estado")
    public ResponseEntity<ApiDataResponse<EstadoEnlaceVerificacionResponse>> estado(
            @Valid @RequestBody(required = false) final VerificarCorreoRequest request) {
        final boolean vigente = verificarCorreoInputPort.esEnlaceVigente(request == null ? null : request.getToken());
        return ResponseEntity.ok(new ApiDataResponse<>(true, new EstadoEnlaceVerificacionResponse(vigente)));
    }
}
