package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.admin;

import co.edu.uco.asistenciasuco.application.features.admin.consultarhistorialcierres.primaryports.dto.CierrePeriodoReporteDTO;
import co.edu.uco.asistenciasuco.application.features.admin.consultarhistorialcierrespaginado.primaryports.ConsultarHistorialCierresPaginadoInputPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiPageResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.PaginacionRequestValidator;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.contract.AuthenticatedUserResolver;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/**
 * PAG-SERVIDOR lote 4: historial de cierres masivos paginado en la base, el mas reciente primero. Mismo item que
 * {@code GET /admin/cierre-masivo/historial}. {@code pagina < 1} o {@code tamano} fuera de 1..100: 400 PAG_001; el perfil
 * ADMINISTRADOR lo valida tambien el SP (SEC_001 -&gt; 403).
 */
@RestController
public final class AdminCierreMasivoHistorialController {

    private final ConsultarHistorialCierresPaginadoInputPort consultarHistorial;
    private final AuthenticatedUserResolver authenticatedUserResolver;

    public AdminCierreMasivoHistorialController(final ConsultarHistorialCierresPaginadoInputPort consultarHistorial,
                                                final AuthenticatedUserResolver authenticatedUserResolver) {
        this.consultarHistorial = Objects.requireNonNull(consultarHistorial);
        this.authenticatedUserResolver = Objects.requireNonNull(authenticatedUserResolver);
    }

    @GetMapping("/api/v1/admin/cierre-masivo/historial/paginado")
    public ResponseEntity<ApiPageResponse<CierrePeriodoReporteDTO>> consultarHistorial(
            @RequestParam(name = "pagina", required = false) final Integer pagina,
            @RequestParam(name = "tamano", required = false) final Integer tamano
    ) {
        final PaginacionRequestValidator.Pagina paginacion = PaginacionRequestValidator.resolver(pagina, tamano);
        final var resultado = consultarHistorial.execute(new ConsultarHistorialCierresPaginadoInputPort.Comando(
                authenticatedUserResolver.requireAuthenticatedUserId(), paginacion.numero(), paginacion.tamano()));
        return ResponseEntity.ok(ApiPageResponse.of(resultado.elementos(), resultado.numeroPagina(), resultado.tamanoPagina(),
                resultado.totalElementos()));
    }
}
