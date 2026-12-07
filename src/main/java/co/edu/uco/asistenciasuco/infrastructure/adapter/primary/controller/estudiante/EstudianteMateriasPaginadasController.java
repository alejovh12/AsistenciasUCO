package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.estudiante;

import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.primaryports.dto.MateriaEstudianteDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.ConsultarMateriasEstudiantePaginadasInputPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.dto.ConsultarMateriasEstudiantePaginadasDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.dto.MateriasEstudiantePaginaDTO;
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

/**
 * PAG-SERVIDOR lote 1: "Mis materias" del estudiante. Una pagina de sus materias (mismo item e indicadores que
 * {@code GET /estudiante/materias}, mas el codigo de la asignatura y el docente) con la busqueda sin tildes resuelta en la base.
 * {@code totalElementos} es el total real que cumple la busqueda.
 */
@RestController
@RequestMapping("/api/v1/estudiante/materias/paginadas")
public final class EstudianteMateriasPaginadasController {

    private final ConsultarMateriasEstudiantePaginadasInputPort consultarMateriasEstudiantePaginadasInputPort;
    private final AuthenticatedUserResolver authenticatedUserResolver;

    public EstudianteMateriasPaginadasController(
            final ConsultarMateriasEstudiantePaginadasInputPort consultarMateriasEstudiantePaginadasInputPort,
            final AuthenticatedUserResolver authenticatedUserResolver) {
        this.consultarMateriasEstudiantePaginadasInputPort = Objects.requireNonNull(consultarMateriasEstudiantePaginadasInputPort);
        this.authenticatedUserResolver = Objects.requireNonNull(authenticatedUserResolver);
    }

    @GetMapping
    public ResponseEntity<ApiPageResponse<MateriaEstudianteDTO>> consultar(
            @RequestParam(name = "busqueda", required = false) final String busqueda,
            @RequestParam(name = "pagina", required = false) final Integer pagina,
            @RequestParam(name = "tamano", required = false) final Integer tamano
    ) {
        // pagina < 1 o tamano fuera de 1..100 es 400 PAG_001; busqueda de mas de 100 caracteres es 400.
        final PaginacionRequestValidator.Pagina paginacion = PaginacionRequestValidator.resolver(pagina, tamano);
        RequestValidationGuard.validate(BusquedaRequestValidator.validate(busqueda));
        final MateriasEstudiantePaginaDTO resultado = consultarMateriasEstudiantePaginadasInputPort.execute(
                new ConsultarMateriasEstudiantePaginadasDTO(authenticatedUserResolver.requireAuthenticatedUserId(), busqueda,
                        paginacion.numero(), paginacion.tamano()));
        return ResponseEntity.ok(ApiPageResponse.of(resultado.materias(), paginacion.numero(), paginacion.tamano(),
                resultado.totalRegistros()));
    }
}
