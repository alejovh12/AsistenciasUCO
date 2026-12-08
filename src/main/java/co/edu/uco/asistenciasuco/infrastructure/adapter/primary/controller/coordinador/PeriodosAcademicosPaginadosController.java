package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.coordinador;

import co.edu.uco.asistenciasuco.application.features.coordinador.consultarperiodosacademicos.primaryports.dto.PeriodoAcademicoDTO;
import co.edu.uco.asistenciasuco.application.features.coordinador.consultarperiodosacademicospaginados.primaryports.ConsultarPeriodosAcademicosPaginadosInputPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiPageResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.BusquedaRequestValidator;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.PaginacionRequestValidator;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.RequestValidationGuard;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.contract.AuthenticatedUserResolver;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/**
 * PAG-SERVIDOR lote 4: pantallas de periodos del administrador, el decano y el coordinador paginadas y filtradas en la base. Mismo item
 * que {@code GET /coordinador/periodos-academicos}, que se conserva para selectores. {@code estado}: PLANEACION, ACTIVO o CERRADO (otro
 * valor no devuelve filas). {@code pagina < 1} o {@code tamano} fuera de 1..100: 400 PAG_001; {@code busqueda} de mas de 100 caracteres:
 * 400. El perfil lo valida tambien el SP (SEC_001 -&gt; 403).
 */
@RestController
public final class PeriodosAcademicosPaginadosController {

    private final ConsultarPeriodosAcademicosPaginadosInputPort consultarPeriodos;
    private final AuthenticatedUserResolver authenticatedUserResolver;

    public PeriodosAcademicosPaginadosController(final ConsultarPeriodosAcademicosPaginadosInputPort consultarPeriodos,
                                                 final AuthenticatedUserResolver authenticatedUserResolver) {
        this.consultarPeriodos = Objects.requireNonNull(consultarPeriodos);
        this.authenticatedUserResolver = Objects.requireNonNull(authenticatedUserResolver);
    }

    @GetMapping("/api/v1/coordinador/periodos-academicos/paginados")
    public ResponseEntity<ApiPageResponse<PeriodoAcademicoDTO>> consultarPeriodos(
            @RequestParam(name = "busqueda", required = false) final String busqueda,
            @RequestParam(name = "estado", required = false) final String estado,
            @RequestParam(name = "pagina", required = false) final Integer pagina,
            @RequestParam(name = "tamano", required = false) final Integer tamano
    ) {
        final PaginacionRequestValidator.Pagina paginacion = PaginacionRequestValidator.resolver(pagina, tamano);
        RequestValidationGuard.validate(BusquedaRequestValidator.validate(busqueda));
        final var resultado = consultarPeriodos.execute(new ConsultarPeriodosAcademicosPaginadosInputPort.Comando(
                authenticatedUserResolver.requireAuthenticatedUserId(), busqueda, estado, paginacion.numero(), paginacion.tamano()));
        return ResponseEntity.ok(ApiPageResponse.of(resultado.elementos(), resultado.numeroPagina(), resultado.tamanoPagina(),
                resultado.totalElementos()));
    }
}
