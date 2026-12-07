package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.admin;

import co.edu.uco.asistenciasuco.application.features.admin.consultarareas.primaryports.dto.AreaDTO;
import co.edu.uco.asistenciasuco.application.features.admin.consultarareaspaginadas.primaryports.ConsultarAreasPaginadasInputPort;
import co.edu.uco.asistenciasuco.application.features.admin.consultardecanos.primaryports.dto.DecanoDTO;
import co.edu.uco.asistenciasuco.application.features.admin.consultardecanospaginados.primaryports.ConsultarDecanosPaginadosInputPort;
import co.edu.uco.asistenciasuco.application.features.admin.consultarfacultades.primaryports.dto.FacultadDTO;
import co.edu.uco.asistenciasuco.application.features.admin.consultarfacultadespaginadas.primaryports.ConsultarFacultadesPaginadasInputPort;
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
 * PAG-SERVIDOR lote 3: Admin &gt; Facultades, Admin &gt; Decanos (y el inicio del administrador) y la pestana Areas paginados y filtrados en
 * la base. Mismo item que las listas completas ({@code GET /admin/facultades}, {@code /admin/decanos}, {@code /admin/areas}), que se
 * conservan para selectores. {@code totalElementos} es el total real que cumple el filtro. {@code pagina < 1} o {@code tamano} fuera
 * de 1..100: 400 PAG_001; {@code busqueda} de mas de 100 caracteres: 400. El perfil lo valida tambien el SP (SEC_001 -&gt; 403).
 */
@RestController
@RequestMapping("/api/v1/admin")
public final class AdminListadosPaginadosController {

    private final ConsultarFacultadesPaginadasInputPort consultarFacultades;
    private final ConsultarDecanosPaginadosInputPort consultarDecanos;
    private final ConsultarAreasPaginadasInputPort consultarAreas;
    private final AuthenticatedUserResolver authenticatedUserResolver;

    public AdminListadosPaginadosController(final ConsultarFacultadesPaginadasInputPort consultarFacultades,
                                            final ConsultarDecanosPaginadosInputPort consultarDecanos,
                                            final ConsultarAreasPaginadasInputPort consultarAreas,
                                            final AuthenticatedUserResolver authenticatedUserResolver) {
        this.consultarFacultades = Objects.requireNonNull(consultarFacultades);
        this.consultarDecanos = Objects.requireNonNull(consultarDecanos);
        this.consultarAreas = Objects.requireNonNull(consultarAreas);
        this.authenticatedUserResolver = Objects.requireNonNull(authenticatedUserResolver);
    }

    @GetMapping("/facultades/paginadas")
    public ResponseEntity<ApiPageResponse<FacultadDTO>> consultarFacultades(
            @RequestParam(name = "busqueda", required = false) final String busqueda,
            @RequestParam(name = "estaActiva", required = false) final Boolean estaActiva,
            @RequestParam(name = "pagina", required = false) final Integer pagina,
            @RequestParam(name = "tamano", required = false) final Integer tamano
    ) {
        final PaginacionRequestValidator.Pagina paginacion = validar(busqueda, pagina, tamano);
        final var resultado = consultarFacultades.execute(new ConsultarFacultadesPaginadasInputPort.Comando(
                authenticatedUserResolver.requireAuthenticatedUserId(), busqueda, estaActiva, paginacion.numero(), paginacion.tamano()));
        return ResponseEntity.ok(ApiPageResponse.of(resultado.elementos(), resultado.numeroPagina(), resultado.tamanoPagina(),
                resultado.totalElementos()));
    }

    @GetMapping("/decanos/paginados")
    public ResponseEntity<ApiPageResponse<DecanoDTO>> consultarDecanos(
            @RequestParam(name = "busqueda", required = false) final String busqueda,
            @RequestParam(name = "estaActivo", required = false) final Boolean estaActivo,
            @RequestParam(name = "pagina", required = false) final Integer pagina,
            @RequestParam(name = "tamano", required = false) final Integer tamano
    ) {
        final PaginacionRequestValidator.Pagina paginacion = validar(busqueda, pagina, tamano);
        final var resultado = consultarDecanos.execute(new ConsultarDecanosPaginadosInputPort.Comando(
                authenticatedUserResolver.requireAuthenticatedUserId(), busqueda, estaActivo, paginacion.numero(), paginacion.tamano()));
        return ResponseEntity.ok(ApiPageResponse.of(resultado.elementos(), resultado.numeroPagina(), resultado.tamanoPagina(),
                resultado.totalElementos()));
    }

    @GetMapping("/areas/paginadas")
    public ResponseEntity<ApiPageResponse<AreaDTO>> consultarAreas(
            @RequestParam(name = "busqueda", required = false) final String busqueda,
            @RequestParam(name = "pagina", required = false) final Integer pagina,
            @RequestParam(name = "tamano", required = false) final Integer tamano
    ) {
        final PaginacionRequestValidator.Pagina paginacion = validar(busqueda, pagina, tamano);
        final var resultado = consultarAreas.execute(new ConsultarAreasPaginadasInputPort.Comando(
                authenticatedUserResolver.requireAuthenticatedUserId(), busqueda, paginacion.numero(), paginacion.tamano()));
        return ResponseEntity.ok(ApiPageResponse.of(resultado.elementos(), resultado.numeroPagina(), resultado.tamanoPagina(),
                resultado.totalElementos()));
    }

    private static PaginacionRequestValidator.Pagina validar(final String busqueda, final Integer pagina, final Integer tamano) {
        final PaginacionRequestValidator.Pagina paginacion = PaginacionRequestValidator.resolver(pagina, tamano);
        RequestValidationGuard.validate(BusquedaRequestValidator.validate(busqueda));
        return paginacion;
    }
}
