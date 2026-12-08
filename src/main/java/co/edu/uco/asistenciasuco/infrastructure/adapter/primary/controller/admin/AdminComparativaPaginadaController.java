package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.admin;

import co.edu.uco.asistenciasuco.application.features.admin.consultarcomparativafacultades.primaryports.ConsultarComparativaFacultadesPaginadaInputPort;
import co.edu.uco.asistenciasuco.application.features.admin.consultarcomparativafacultades.primaryports.dto.ComparativaFacultadDTO;
import co.edu.uco.asistenciasuco.application.features.admin.consultarcomparativafacultades.primaryports.dto.ConsultarComparativaFacultadesDTO;
import co.edu.uco.asistenciasuco.application.features.common.dto.PaginaEnMemoriaDTO;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiPageResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.PaginacionRequestValidator;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.contract.AuthenticatedUserResolver;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * PAG-SERVIDOR lote 5: comparativa de facultades de la institucion paginada en el servidor (HU139). Mismo item y mismo orden que
 * {@code GET /admin/comparativa-facultades}; la pagina se corta sobre la comparativa cacheada. {@code pagina < 1} o {@code tamano}
 * fuera de 1..100: 400 PAG_001.
 */
@RestController
public final class AdminComparativaPaginadaController {

    private final ConsultarComparativaFacultadesPaginadaInputPort comparativa;
    private final AuthenticatedUserResolver authenticatedUserResolver;

    public AdminComparativaPaginadaController(final ConsultarComparativaFacultadesPaginadaInputPort comparativa,
                                              final AuthenticatedUserResolver authenticatedUserResolver) {
        this.comparativa = Objects.requireNonNull(comparativa, "ConsultarComparativaFacultadesPaginadaInputPort es obligatorio.");
        this.authenticatedUserResolver = Objects.requireNonNull(authenticatedUserResolver, "AuthenticatedUserResolver es obligatorio.");
    }

    @GetMapping("/api/v1/admin/comparativa-facultades/paginada")
    public ResponseEntity<ApiPageResponse<ComparativaFacultadDTO>> consultarComparativa(
            @RequestParam(name = "idPeriodoAcademico", required = false) final UUID idPeriodoAcademico,
            @RequestParam(name = "pagina", required = false) final Integer pagina,
            @RequestParam(name = "tamano", required = false) final Integer tamano
    ) {
        final PaginacionRequestValidator.Pagina paginacion = PaginacionRequestValidator.resolver(pagina, tamano);
        final PaginaEnMemoriaDTO<ComparativaFacultadDTO> resultado = comparativa.execute(
                new ConsultarComparativaFacultadesDTO(authenticatedUserResolver.requireAuthenticatedUserId(), idPeriodoAcademico),
                paginacion.numero(), paginacion.tamano());
        return ResponseEntity.ok(ApiPageResponse.of(resultado.elementos(), resultado.numeroPagina(), resultado.tamanoPagina(),
                resultado.totalElementos()));
    }
}
