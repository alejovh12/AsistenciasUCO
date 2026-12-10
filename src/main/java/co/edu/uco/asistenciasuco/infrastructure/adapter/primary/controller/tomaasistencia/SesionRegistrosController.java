package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.tomaasistencia;

import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarregistrossesion.primaryports.ConsultarRegistrosSesionInputPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiPageResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.tomaasistencia.response.TomaAsistenciaHttpResponses;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.tomaasistencia.response.TomaAsistenciaHttpResponses.RegistroSesionResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.contract.AuthenticatedUserResolver;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.PaginacionRequestValidator;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.RequestValidationGuard;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;
import java.util.UUID;

/**
 * PAG-SERVIDOR lote 6: detalle de una sesion del docente titular (estudiantes activos con documento y ultimo registro) paginado
 * y con busqueda en la base de datos. Antes el navegador unia el padron completo con todas las asistencias del grupo.
 */
@RestController
public final class SesionRegistrosController {

    private final ConsultarRegistrosSesionInputPort consultarRegistros;
    private final AuthenticatedUserResolver authenticatedUserResolver;

    public SesionRegistrosController(final ConsultarRegistrosSesionInputPort consultarRegistros,
                                     final AuthenticatedUserResolver authenticatedUserResolver) {
        this.consultarRegistros = Objects.requireNonNull(consultarRegistros, "ConsultarRegistrosSesionInputPort es obligatorio.");
        this.authenticatedUserResolver = Objects.requireNonNull(authenticatedUserResolver, "AuthenticatedUserResolver es obligatorio.");
    }

    @GetMapping("/api/v1/sesiones/{sesionId}/registros/paginados")
    public ResponseEntity<ApiPageResponse<RegistroSesionResponse>> registros(
            @PathVariable final UUID sesionId,
            @RequestParam(name = "busqueda", required = false) final String busqueda,
            @RequestParam(name = "pagina", required = false) final Integer pagina,
            @RequestParam(name = "tamano", required = false) final Integer tamano
    ) {
        RequestValidationGuard.validate(PaginacionRequestValidator.validate(pagina, tamano), PaginacionRequestValidator.CODIGO);
        return ResponseEntity.ok(TomaAsistenciaHttpResponses.pagina(consultarRegistros.execute(new ConsultarRegistrosSesionInputPort.Consulta(
                sesionId, busqueda, pagina, tamano, authenticatedUserResolver.requireAuthenticatedUserId())), RegistroSesionResponse::from));
    }
}
