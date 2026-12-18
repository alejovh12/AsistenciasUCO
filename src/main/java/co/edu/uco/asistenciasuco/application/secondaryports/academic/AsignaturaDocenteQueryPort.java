package co.edu.uco.asistenciasuco.application.secondaryports.academic;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.AsignaturaDocenteProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaAsignaturasDocenteProjection;

import java.util.List;
import java.util.UUID;

public interface AsignaturaDocenteQueryPort {

    List<AsignaturaDocenteProjection> consultarAsignaturasDocente(UUID idDocente);

    /**
     * PAG-SERVIDOR lote 1: una pagina de los grupos del docente titular ({@code usp_consultar_grupos_docente_paginado}). Recibe el
     * USUARIO ejecutor; la busqueda (sin tildes), el nivel formativo, el grupo, el periodo vigente (N-04) y la pagina los resuelve la base.
     */
    PaginaAsignaturasDocenteProjection consultarAsignaturasDocentePaginadas(UUID usuarioEjecutor, String busqueda, UUID idTipoPrograma,
                                                                           UUID idGrupo, boolean soloPeriodoVigente, int pagina, int tamano);
}
