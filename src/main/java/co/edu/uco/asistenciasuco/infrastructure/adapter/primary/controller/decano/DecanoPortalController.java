package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.decano;

import co.edu.uco.asistenciasuco.infrastructure.audit.web.AuditableOperation;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcoordinadores.primaryports.ConsultarCoordinadoresInputPort;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcoordinadores.primaryports.dto.CoordinadorDTO;
import co.edu.uco.asistenciasuco.application.features.decano.crearcoordinador.primaryports.CrearCoordinadorInputPort;
import co.edu.uco.asistenciasuco.application.features.decano.crearcoordinador.primaryports.dto.CrearCoordinadorDTO;
import co.edu.uco.asistenciasuco.application.features.decano.crearcoordinador.primaryports.dto.ProgramaNuevoDTO;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.decano.response.CrearCoordinadorResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.decano.request.CrearCoordinadorRequest;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiDataResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiPageResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.PaginacionRequestValidator;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.contract.AuthenticatedUserResolver;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Portal del decano (F-DEC-004: paginacion en servidor con ApiPageResponse en /coordinadores).
 */
@RestController
@RequestMapping("/api/v1/decano")
public final class DecanoPortalController {

    private final ConsultarCoordinadoresInputPort consultarCoordinadoresInputPort;
    private final CrearCoordinadorInputPort crearCoordinadorInputPort;
    private final AuthenticatedUserResolver authenticatedUserResolver;

    public DecanoPortalController(
            final ConsultarCoordinadoresInputPort consultarCoordinadoresInputPort,
            final CrearCoordinadorInputPort crearCoordinadorInputPort,
            final AuthenticatedUserResolver authenticatedUserResolver
    ) {
        this.consultarCoordinadoresInputPort = consultarCoordinadoresInputPort;
        this.crearCoordinadorInputPort = crearCoordinadorInputPort;
        this.authenticatedUserResolver = authenticatedUserResolver;
    }

    /**
     * CIERRE-W1B: filtros opcionales {@code busqueda}, {@code estaActivo} y {@code sinPrograma}; la paginacion, los
     * filtros y el ambito (facultad del decano) se resuelven en el SP.
     */
    @GetMapping("/coordinadores")
    public ResponseEntity<ApiPageResponse<CoordinadorDTO>> consultarCoordinadores(
            @RequestParam(name = "pagina", required = false) final Integer pagina,
            @RequestParam(name = "tamano", required = false) final Integer tamano,
            @RequestParam(name = "busqueda", required = false) final String busqueda,
            @RequestParam(name = "estaActivo", required = false) final Boolean estaActivo,
            @RequestParam(name = "sinPrograma", required = false) final Boolean sinPrograma
    ) {
        // Una sola regla de paginacion (CULM-001 D.9-a): 400 PAG_001 con details[] (PaginacionRequestValidator).
        final PaginacionRequestValidator.Pagina solicitada = PaginacionRequestValidator.resolver(pagina, tamano);
        final var resultado = consultarCoordinadoresInputPort.execute(
                authenticatedUserResolver.requireAuthenticatedUserId(), busqueda, estaActivo, sinPrograma,
                solicitada.numero(), solicitada.tamano());
        return ResponseEntity.ok(ApiPageResponse.of(
                resultado.elementos(),
                resultado.numeroPagina(),
                resultado.tamanoPagina(),
                resultado.totalElementos()
        ));
    }

    @AuditableOperation(action = "CREAR_COORDINADOR", resourceType = "COORDINADOR", metadataRequestFields = {"idPrograma"})
    @PostMapping("/coordinadores")
    public ResponseEntity<ApiDataResponse<CrearCoordinadorResponse>> crearCoordinador(@Valid @RequestBody final CrearCoordinadorRequest request) {
        final var programa = request == null ? null : request.getProgramaNuevo();
        final var resultado = crearCoordinadorInputPort.execute(new CrearCoordinadorDTO(
                request == null ? null : request.getTipoIdentificacionId(),
                request == null ? null : request.getNumeroIdentificacion(),
                request == null ? null : request.getPrimerNombre(),
                request == null ? null : request.getSegundoNombre(),
                request == null ? null : request.getPrimerApellido(),
                request == null ? null : request.getSegundoApellido(),
                request == null ? null : request.getCorreo(),
                request == null ? null : request.getIdPrograma(),
                authenticatedUserResolver.requireAuthenticatedUserId(),
                programa == null ? null : new ProgramaNuevoDTO(
                        programa.nombre(), programa.idTipoPrograma(), programa.idModalidad(), programa.idJornada())
        ));
        // DEC-065 (5): ya no responde data=null; devuelve el coordinador y el programa vinculado o creado.
        return ResponseEntity.ok(new ApiDataResponse<>(true, new CrearCoordinadorResponse(
                resultado.idCoordinador(), resultado.idPrograma(), resultado.nombrePrograma())));
    }
}
