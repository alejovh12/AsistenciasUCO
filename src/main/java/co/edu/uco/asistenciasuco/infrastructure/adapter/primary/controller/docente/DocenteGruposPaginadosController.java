package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.docente;

import co.edu.uco.asistenciasuco.application.features.docente.consultarasignaturas.primaryports.dto.AsignaturaDocenteDTO;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.ConsultarGruposDocentePaginadosInputPort;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.dto.ConsultarGruposDocentePaginadosDTO;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.dto.GruposDocentePaginaDTO;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiPageResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.BusquedaRequestValidator;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.PaginacionRequestValidator;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.RequestValidationGuard;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.contract.AuthenticatedUserResolver;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;
import java.util.UUID;

/**
 * PAG-SERVIDOR lote 1: "Mis grupos" e inicio del docente. Una pagina de sus grupos (mismo item que {@code GET /docente/asignaturas},
 * mas el codigo de la asignatura) con la busqueda sin tildes, el nivel formativo y, para abrir un grupo desde un enlace, el id del
 * grupo, resueltos en la base. {@code soloPeriodoVigente=true} (N-04, inicio del docente) deja solo los grupos del periodo vigente.
 * {@code totalElementos} es el total real que cumple el filtro.
 */
@RestController
@RequestMapping("/api/v1/docente/grupos")
public final class DocenteGruposPaginadosController {

    private final ConsultarGruposDocentePaginadosInputPort consultarGruposDocentePaginadosInputPort;
    private final AuthenticatedUserResolver authenticatedUserResolver;

    public DocenteGruposPaginadosController(final ConsultarGruposDocentePaginadosInputPort consultarGruposDocentePaginadosInputPort,
                                            final AuthenticatedUserResolver authenticatedUserResolver) {
        this.consultarGruposDocentePaginadosInputPort = Objects.requireNonNull(consultarGruposDocentePaginadosInputPort);
        this.authenticatedUserResolver = Objects.requireNonNull(authenticatedUserResolver);
    }

    @GetMapping
    public ResponseEntity<ApiPageResponse<AsignaturaDocenteDTO>> consultar(
            @RequestParam(name = "busqueda", required = false) final String busqueda,
            @RequestParam(name = "idTipoPrograma", required = false) final UUID idTipoPrograma,
            @RequestParam(name = "grupoId", required = false) final UUID grupoId,
            @RequestParam(name = "soloPeriodoVigente", required = false) final Boolean soloPeriodoVigente,
            @RequestParam(name = "pagina", required = false) final Integer pagina,
            @RequestParam(name = "tamano", required = false) final Integer tamano
    ) {
        // pagina < 1 o tamano fuera de 1..100 es 400 PAG_001; busqueda de mas de 100 caracteres es 400.
        final PaginacionRequestValidator.Pagina paginacion = PaginacionRequestValidator.resolver(pagina, tamano);
        RequestValidationGuard.validate(BusquedaRequestValidator.validate(busqueda));
        final GruposDocentePaginaDTO resultado = consultarGruposDocentePaginadosInputPort.execute(new ConsultarGruposDocentePaginadosDTO(
                authenticatedUserResolver.requireAuthenticatedUserId(), busqueda, idTipoPrograma, grupoId, soloPeriodoVigente,
                paginacion.numero(), paginacion.tamano()));
        return ResponseEntity.ok(ApiPageResponse.of(resultado.grupos(), paginacion.numero(), paginacion.tamano(),
                resultado.totalRegistros()));
    }
}
