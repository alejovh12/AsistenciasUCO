package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.coordinador;

import co.edu.uco.asistenciasuco.infrastructure.audit.web.AuditableOperation;
import co.edu.uco.asistenciasuco.application.features.coordinador.consultarestudiantesprograma.primaryports.dto.EstudianteProgramaDTO;
import co.edu.uco.asistenciasuco.application.features.coordinador.consultarperiodosacademicos.primaryports.dto.PeriodoAcademicoDTO;
import co.edu.uco.asistenciasuco.application.features.coordinador.consultarestudiantesprograma.primaryports.ConsultarEstudiantesProgramaInputPort;
import co.edu.uco.asistenciasuco.application.features.coordinador.consultarperiodosacademicos.primaryports.ConsultarPeriodosAcademicosInputPort;
import co.edu.uco.asistenciasuco.application.features.coordinador.gestionarasignatura.primaryports.GestionarAsignaturaInputPort;
import co.edu.uco.asistenciasuco.application.features.coordinador.gestionarasignatura.primaryports.dto.EstadoAsignaturaDTO;
import co.edu.uco.asistenciasuco.application.features.coordinador.gestionarasignatura.primaryports.dto.GuardarAsignaturaDTO;
import co.edu.uco.asistenciasuco.application.features.coordinador.gestionarplanestudio.primaryports.GestionarPlanEstudioInputPort;
import co.edu.uco.asistenciasuco.application.features.coordinador.gestionarplanestudio.primaryports.dto.GuardarPlanEstudioDTO;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.coordinador.request.CambiarEstadoAsignaturaRequest;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.coordinador.request.GuardarAsignaturaRequest;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.coordinador.request.GuardarPlanEstudioRequest;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.coordinador.response.EstadoAsignaturaResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiDataMensajeResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiDataResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiListResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiPageResponse;
import co.edu.uco.asistenciasuco.application.features.coordinador.consultarestudiantesprograma.primaryports.dto.ConsultarEstudiantesProgramaDTO;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.contract.AuthenticatedUserResolver;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/coordinador")
public final class CoordinadorPortalController {

    private final ConsultarPeriodosAcademicosInputPort consultarPeriodosAcademicosInputPort;
    private final ConsultarEstudiantesProgramaInputPort consultarEstudiantesProgramaInputPort;
    private final GestionarPlanEstudioInputPort gestionarPlanEstudioInputPort;
    private final GestionarAsignaturaInputPort gestionarAsignaturaInputPort;
    private final AuthenticatedUserResolver authenticatedUserResolver;

    public CoordinadorPortalController(
            final ConsultarPeriodosAcademicosInputPort consultarPeriodosAcademicosInputPort,
            final ConsultarEstudiantesProgramaInputPort consultarEstudiantesProgramaInputPort,
            final GestionarPlanEstudioInputPort gestionarPlanEstudioInputPort,
            final GestionarAsignaturaInputPort gestionarAsignaturaInputPort,
            final AuthenticatedUserResolver authenticatedUserResolver
    ) {
        this.consultarPeriodosAcademicosInputPort = consultarPeriodosAcademicosInputPort;
        this.consultarEstudiantesProgramaInputPort = consultarEstudiantesProgramaInputPort;
        this.gestionarPlanEstudioInputPort = gestionarPlanEstudioInputPort;
        this.gestionarAsignaturaInputPort = gestionarAsignaturaInputPort;
        this.authenticatedUserResolver = authenticatedUserResolver;
    }


    @PostMapping("/planes-estudio")
    @AuditableOperation(action = "CREAR_PLAN_ESTUDIO", resourceType = "PLAN_ESTUDIO")
    public ResponseEntity<ApiDataResponse<Void>> crearPlanEstudio(@Valid @RequestBody final GuardarPlanEstudioRequest request) {
        gestionarPlanEstudioInputPort.guardar(new GuardarPlanEstudioDTO(
                null,
                request == null ? null : request.getInp(),
                authenticatedUserResolver.requireAuthenticatedUserId()
        ));
        return ResponseEntity.ok(new ApiDataResponse<>(true, null));
    }
    @PutMapping("/planes-estudio/{id}")
    @AuditableOperation(action = "ACTUALIZAR_PLAN_ESTUDIO", resourceType = "PLAN_ESTUDIO", resourceIdPathVariable = "id")
    public ResponseEntity<ApiDataResponse<Void>> actualizarPlanEstudio(
            @PathVariable final UUID id,
            @Valid @RequestBody final GuardarPlanEstudioRequest request
    ) {
        gestionarPlanEstudioInputPort.guardar(new GuardarPlanEstudioDTO(
                id,
                request == null ? null : request.getInp(),
                authenticatedUserResolver.requireAuthenticatedUserId()
        ));
        return ResponseEntity.ok(new ApiDataResponse<>(true, null));
    }
    @PatchMapping("/planes-estudio/{id}/toggle-estado")
    @AuditableOperation(action = "CAMBIAR_ESTADO_PLAN_ESTUDIO", resourceType = "PLAN_ESTUDIO", resourceIdPathVariable = "id")
    public ResponseEntity<ApiDataResponse<Void>> toggleEstadoPlanEstudio(@PathVariable final UUID id) {
        gestionarPlanEstudioInputPort.cambiarEstado(id, authenticatedUserResolver.requireAuthenticatedUserId());
        return ResponseEntity.ok(new ApiDataResponse<>(true, null));
    }
    @PostMapping("/planes-estudio/{id}/semestres")
    public ResponseEntity<ApiDataResponse<Void>> agregarSemestrePlan(@PathVariable final UUID id) {
        gestionarPlanEstudioInputPort.agregarSemestre(id, authenticatedUserResolver.requireAuthenticatedUserId());
        return ResponseEntity.ok(new ApiDataResponse<>(true, null));
    }
    @DeleteMapping("/planes-estudio/{id}/semestres/{numero}")
    public ResponseEntity<ApiDataResponse<Void>> eliminarSemestrePlan(@PathVariable final UUID id, @PathVariable final Integer numero) {
        gestionarPlanEstudioInputPort.quitarSemestre(id, numero, authenticatedUserResolver.requireAuthenticatedUserId());
        return ResponseEntity.ok(new ApiDataResponse<>(true, null));
    }

    @PostMapping("/planes-estudio/{id}/asignaturas")
    @AuditableOperation(action = "CREAR_ASIGNATURA", resourceType = "PLAN_ESTUDIO", resourceIdPathVariable = "id")
    public ResponseEntity<ApiDataResponse<Void>> crearAsignaturaPlan(
            @PathVariable final UUID id,
            @Valid @RequestBody final GuardarAsignaturaRequest request
    ) {
        gestionarAsignaturaInputPort.crear(
                toAsignaturaDTO(null, id, request, authenticatedUserResolver.requireAuthenticatedUserId())
        );
        return ResponseEntity.ok(new ApiDataResponse<>(true, null));
    }
    @PutMapping("/planes-estudio/{planId}/asignaturas/{asigId}")
    @AuditableOperation(action = "ACTUALIZAR_ASIGNATURA", resourceType = "ASIGNATURA", resourceIdPathVariable = "asigId")
    public ResponseEntity<ApiDataResponse<Void>> actualizarAsignaturaPlan(
            @PathVariable final UUID planId,
            @PathVariable final UUID asigId,
            @Valid @RequestBody final GuardarAsignaturaRequest request
    ) {
        gestionarAsignaturaInputPort.actualizar(toAsignaturaDTO(
                asigId, planId, request, authenticatedUserResolver.requireAuthenticatedUserId()));
        return ResponseEntity.ok(new ApiDataResponse<>(true, null));
    }
    // CULM-001 A.2-14: el stub 501 DELETE /planes-estudio/{planId}/asignaturas/{asigId} se retira; B2 la recrea con
    // usp_desvincular_asignatura_plan.

    @PatchMapping("/asignaturas/{id}/estado")
    @AuditableOperation(action = "CAMBIAR_ESTADO_ASIGNATURA", resourceType = "ASIGNATURA", resourceIdPathVariable = "id")
    public ResponseEntity<ApiDataMensajeResponse<EstadoAsignaturaResponse>> toggleEstadoAsignatura(
            @PathVariable final UUID id,
            @Valid @RequestBody(required = false) final CambiarEstadoAsignaturaRequest request
    ) {
        final Boolean estaActivaDeseada = request == null ? null : request.getEstaActiva();
        final EstadoAsignaturaDTO resultado = gestionarAsignaturaInputPort.toggleEstado(
                id, estaActivaDeseada, authenticatedUserResolver.requireAuthenticatedUserId());
        return ResponseEntity.ok(new ApiDataMensajeResponse<>(true, EstadoAsignaturaResponse.from(resultado), resultado.mensajeUsuario()));
    }

    @GetMapping("/periodos-academicos")
    public ResponseEntity<ApiListResponse<PeriodoAcademicoDTO>> consultarPeriodosAcademicos(
            @org.springframework.web.bind.annotation.RequestParam(name = "estado", required = false) final String estado) {
        final var data = consultarPeriodosAcademicosInputPort.execute(estado);
        return ResponseEntity.ok(new ApiListResponse<>(true, data, data.size()));
    }
    // HU096/HU097/HU098: el periodo es unico por institucion; crearlo, modificarlo y eliminarlo es del ADMINISTRADOR
    // (AdminPeriodoAcademicoController, /api/v1/admin/periodos-academicos). Aqui solo se consulta (CULM-001 A.2-14: el
    // stub 501 PATCH /periodos-academicos/{id}/estado se retira).

    @GetMapping("/estudiantes")
    public ResponseEntity<ApiPageResponse<EstudianteProgramaDTO>> consultarEstudiantesPrograma(
            @org.springframework.web.bind.annotation.RequestParam(name = "programaId", required = false) final UUID programaId,
            @org.springframework.web.bind.annotation.RequestParam(name = "busqueda", required = false) final String busqueda,
            @org.springframework.web.bind.annotation.RequestParam(name = "estaActivo", required = false) final Boolean estaActivo,
            @org.springframework.web.bind.annotation.RequestParam(name = "pagina", defaultValue = "1") final int pagina,
            @org.springframework.web.bind.annotation.RequestParam(name = "tamano", defaultValue = "20") final int tamano) {
        final var resultado = consultarEstudiantesProgramaInputPort.execute(new ConsultarEstudiantesProgramaDTO(
                authenticatedUserResolver.requireAuthenticatedUserId(), programaId, busqueda, estaActivo, pagina, tamano));
        return ResponseEntity.ok(ApiPageResponse.of(resultado.elementos(), pagina, tamano, resultado.total()));
    }

    private static GuardarAsignaturaDTO toAsignaturaDTO(
            final UUID asignaturaId,
            final UUID planId,
            final GuardarAsignaturaRequest request,
            final UUID usuarioEjecutor
    ) {
        return new GuardarAsignaturaDTO(
                asignaturaId,
                planId,
                request == null ? null : request.getCodigo(),
                request == null ? null : request.getNombre(),
                request == null ? null : request.getCreditos(),
                request == null ? null : request.getSemestreNumero(),
                request == null ? null : request.getNombreArea(),
                request == null ? null : request.getNombreComponente(),
                request == null ? null : request.getCodigoCaracter(),
                usuarioEjecutor,
                request == null ? null : request.getHorasSemanales()
        );
    }
}
