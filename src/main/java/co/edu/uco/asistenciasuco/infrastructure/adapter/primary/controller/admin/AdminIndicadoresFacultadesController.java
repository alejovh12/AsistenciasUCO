package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.admin;

import co.edu.uco.asistenciasuco.application.features.admin.consultarindicadoresfacultades.primaryports.ConsultarIndicadoresFacultadesInputPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiDataResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.contract.AuthenticatedUserResolver;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/**
 * E2E P3 Ola 1 F5: indicadores de la cabecera de Admin &gt; Facultades ({@code total}, {@code activas}, {@code inactivas}, {@code conDecano}).
 * Reemplaza el pedido de {@code GET /admin/facultades} completo que la pantalla hacia solo para contar. El perfil lo valida la base (SEC_001 -&gt; 403).
 */
@RestController
@RequestMapping("/api/v1/admin")
public final class AdminIndicadoresFacultadesController {

    private final ConsultarIndicadoresFacultadesInputPort consultarIndicadores;
    private final AuthenticatedUserResolver authenticatedUserResolver;

    public AdminIndicadoresFacultadesController(final ConsultarIndicadoresFacultadesInputPort consultarIndicadores,
                                                final AuthenticatedUserResolver authenticatedUserResolver) {
        this.consultarIndicadores = Objects.requireNonNull(consultarIndicadores);
        this.authenticatedUserResolver = Objects.requireNonNull(authenticatedUserResolver);
    }

    @GetMapping("/facultades/indicadores")
    public ResponseEntity<ApiDataResponse<ConsultarIndicadoresFacultadesInputPort.Resultado>> consultarIndicadores() {
        return ResponseEntity.ok(new ApiDataResponse<>(true, consultarIndicadores.execute(
                new ConsultarIndicadoresFacultadesInputPort.Comando(authenticatedUserResolver.requireAuthenticatedUserId()))));
    }
}
