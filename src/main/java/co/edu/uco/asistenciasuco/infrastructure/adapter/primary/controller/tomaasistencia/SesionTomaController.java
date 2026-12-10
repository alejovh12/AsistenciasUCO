package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.tomaasistencia;

import co.edu.uco.asistenciasuco.application.features.tomaasistencia.abrirtoma.primaryports.AbrirTomaAsistenciaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarresumensesion.primaryports.ConsultarResumenTomasSesionInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarresumensesionpaginado.primaryports.ConsultarResumenTomasSesionPaginadoInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultartomassesion.primaryports.ConsultarTomasSesionInputPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiDataResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiPageResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.tomaasistencia.request.TomaAsistenciaRequests;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.tomaasistencia.response.TomaAsistenciaHttpResponses;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.tomaasistencia.response.TomaAsistenciaHttpResponses.ResumenTomasEstudiantePaginadoResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.tomaasistencia.response.TomaAsistenciaHttpResponses.ResumenTomasEstudianteResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.tomaasistencia.response.TomaAsistenciaHttpResponses.TomaAsistenciaResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.tomaasistencia.response.TomaAsistenciaHttpResponses.TomaCerradaAnteriorResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.tomaasistencia.response.TomaAsistenciaHttpResponses.TomasSesionResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.contract.AuthenticatedUserResolver;
import co.edu.uco.asistenciasuco.infrastructure.audit.web.AuditableOperation;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.PaginacionRequestValidator;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.RequestValidationGuard;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * CULM-001 B.2 (DEC-013, contrato 3.2.5): el docente titular abre tomas de asistencia en una sesion y consulta sus tomas
 * con la ventana de registro. La titularidad se valida en Application y en la base de datos.
 */
@RestController
@RequestMapping("/api/v1/sesiones/{sesionId}/tomas")
public final class SesionTomaController {

    private final AbrirTomaAsistenciaInputPort abrirToma;
    private final ConsultarTomasSesionInputPort consultarTomas;
    private final ConsultarResumenTomasSesionInputPort consultarResumen;
    private final ConsultarResumenTomasSesionPaginadoInputPort consultarResumenPaginado;
    private final AuthenticatedUserResolver authenticatedUserResolver;

    public SesionTomaController(
            final AbrirTomaAsistenciaInputPort abrirToma,
            final ConsultarTomasSesionInputPort consultarTomas,
            final ConsultarResumenTomasSesionInputPort consultarResumen,
            final ConsultarResumenTomasSesionPaginadoInputPort consultarResumenPaginado,
            final AuthenticatedUserResolver authenticatedUserResolver
    ) {
        this.abrirToma = Objects.requireNonNull(abrirToma, "AbrirTomaAsistenciaInputPort es obligatorio.");
        this.consultarTomas = Objects.requireNonNull(consultarTomas, "ConsultarTomasSesionInputPort es obligatorio.");
        this.consultarResumen = Objects.requireNonNull(consultarResumen, "ConsultarResumenTomasSesionInputPort es obligatorio.");
        this.consultarResumenPaginado = Objects.requireNonNull(consultarResumenPaginado,
                "ConsultarResumenTomasSesionPaginadoInputPort es obligatorio.");
        this.authenticatedUserResolver = Objects.requireNonNull(authenticatedUserResolver, "AuthenticatedUserResolver es obligatorio.");
    }

    @PostMapping
    @AuditableOperation(action = "ABRIR_TOMA_ASISTENCIA", resourceType = "SESION", resourceIdPathVariable = "sesionId")
    public ResponseEntity<ApiDataResponse<TomaAsistenciaResponse>> abrir(
            @PathVariable final UUID sesionId,
            @Valid @RequestBody(required = false) final TomaAsistenciaRequests.AbrirToma request
    ) {
        final AbrirTomaAsistenciaInputPort.Resultado resultado = abrirToma.execute(new AbrirTomaAsistenciaInputPort.Comando(
                sesionId, request == null ? null : request.modo(), authenticatedUserResolver.requireAuthenticatedUserId()));
        return ResponseEntity.created(URI.create("/api/v1/tomas/" + resultado.toma().idToma()))
                .body(new ApiDataResponse<>(true, TomaAsistenciaResponse.from(resultado.toma(),
                        TomaCerradaAnteriorResponse.from(resultado.tomaCerradaAnterior()))));
    }

    @GetMapping
    public ResponseEntity<ApiDataResponse<TomasSesionResponse>> consultar(@PathVariable final UUID sesionId) {
        return ResponseEntity.ok(new ApiDataResponse<>(true, TomasSesionResponse.from(consultarTomas.execute(
                new ConsultarTomasSesionInputPort.Consulta(sesionId, authenticatedUserResolver.requireAuthenticatedUserId())))));
    }

    /** PC (puntos de control): resumen por estudiante de la sesion en minutos y estado (solo el docente titular). */
    @GetMapping("/resumen")
    public ResponseEntity<ApiDataResponse<List<ResumenTomasEstudianteResponse>>> resumen(@PathVariable final UUID sesionId) {
        return ResponseEntity.ok(new ApiDataResponse<>(true, consultarResumen.execute(
                        new ConsultarResumenTomasSesionInputPort.Consulta(sesionId, authenticatedUserResolver.requireAuthenticatedUserId()))
                .stream().map(ResumenTomasEstudianteResponse::from).toList()));
    }

    /** PAG-SERVIDOR lote 6: resumen paginado en la BD, con la busqueda por nombre y el estado de cada estudiante en cada toma. */
    @GetMapping("/resumen/paginado")
    public ResponseEntity<ApiPageResponse<ResumenTomasEstudiantePaginadoResponse>> resumenPaginado(
            @PathVariable final UUID sesionId,
            @RequestParam(name = "busqueda", required = false) final String busqueda,
            @RequestParam(name = "pagina", required = false) final Integer pagina,
            @RequestParam(name = "tamano", required = false) final Integer tamano
    ) {
        RequestValidationGuard.validate(PaginacionRequestValidator.validate(pagina, tamano), PaginacionRequestValidator.CODIGO);
        return ResponseEntity.ok(TomaAsistenciaHttpResponses.pagina(consultarResumenPaginado.execute(
                new ConsultarResumenTomasSesionPaginadoInputPort.Consulta(sesionId, busqueda, pagina, tamano,
                        authenticatedUserResolver.requireAuthenticatedUserId())), ResumenTomasEstudiantePaginadoResponse::from));
    }
}
