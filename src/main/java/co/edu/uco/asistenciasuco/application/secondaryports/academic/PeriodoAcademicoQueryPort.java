package co.edu.uco.asistenciasuco.application.secondaryports.academic;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaPeriodosAdminProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PeriodoAcademicoProjection;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PeriodoAcademicoQueryPort {

    List<PeriodoAcademicoProjection> consultarPeriodosAcademicos();

    /** CIERRE-W2A: periodos cuyo {@code estado} (PLANEACION, ACTIVO, CERRADO) coincide; el filtro lo aplica la BD. */
    List<PeriodoAcademicoProjection> consultarPeriodosAcademicosPorEstado(String estado);

    Optional<PeriodoAcademicoProjection> consultarPeriodoAcademicoPorId(UUID idPeriodoAcademico);

    /**
     * CULM-001 D.9-a (F-ADM-030): periodos de la institucion del administrador, paginados y con {@code esVigente}. El SP exige el perfil
     * ADMINISTRADOR (SEC_001, 403) y la paginacion valida (PAG_001, 400).
     */
    PaginaPeriodosAdminProjection consultarPeriodosAdministrador(UUID idUsuarioEjecutor, int pagina, int tamano);

    /**
     * PAG-SERVIDOR lote 4: una pagina de periodos (administrador, decano o coordinador) con la busqueda (codigo o nombre, sin tildes) y
     * el estado resueltos en la BD ({@code usp_consultar_periodos_academicos_consulta_paginado}); la mas reciente primero.
     */
    PaginaProjection<PeriodoAcademicoProjection> consultarPeriodosAcademicosPaginados(UUID usuarioEjecutor, String busqueda, String estado,
                                                                                     int pagina, int tamano);
}
