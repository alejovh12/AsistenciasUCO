package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.decano;

import co.edu.uco.asistenciasuco.application.features.common.dto.PaginaEnMemoriaDTO;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.ConsultarComparativaProgramasPaginadaInputPort;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.dto.ComparativaProgramaDTO;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.dto.ConsultarComparativaProgramasDTO;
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
 * PAG-SERVIDOR lote 5: comparativa de programas de la facultad del decano paginada en el servidor (HU103). Mismo item y mismo
 * orden que {@code GET /decano/comparativa-programas}; la pagina se corta sobre la comparativa cacheada. {@code pagina < 1} o
 * {@code tamano} fuera de 1..100: 400 PAG_001.
 */
@RestController
public final class DecanoComparativaPaginadaController {

    private final ConsultarComparativaProgramasPaginadaInputPort comparativa;
    private final AuthenticatedUserResolver authenticatedUserResolver;

    public DecanoComparativaPaginadaController(final ConsultarComparativaProgramasPaginadaInputPort comparativa,
                                               final AuthenticatedUserResolver authenticatedUserResolver) {
        this.comparativa = Objects.requireNonNull(comparativa, "ConsultarComparativaProgramasPaginadaInputPort es obligatorio.");
        this.authenticatedUserResolver = Objects.requireNonNull(authenticatedUserResolver, "AuthenticatedUserResolver es obligatorio.");
    }

    @GetMapping("/api/v1/decano/comparativa-programas/paginada")
    public ResponseEntity<ApiPageResponse<ComparativaProgramaDTO>> consultarComparativa(
            @RequestParam(name = "idPeriodoAcademico", required = false) final UUID idPeriodoAcademico,
            @RequestParam(name = "pagina", required = false) final Integer pagina,
            @RequestParam(name = "tamano", required = false) final Integer tamano
    ) {
        final PaginacionRequestValidator.Pagina paginacion = PaginacionRequestValidator.resolver(pagina, tamano);
        final PaginaEnMemoriaDTO<ComparativaProgramaDTO> resultado = comparativa.execute(
                new ConsultarComparativaProgramasDTO(authenticatedUserResolver.requireAuthenticatedUserId(), idPeriodoAcademico),
                paginacion.numero(), paginacion.tamano());
        return ResponseEntity.ok(ApiPageResponse.of(resultado.elementos(), resultado.numeroPagina(), resultado.tamanoPagina(),
                resultado.totalElementos()));
    }
}
