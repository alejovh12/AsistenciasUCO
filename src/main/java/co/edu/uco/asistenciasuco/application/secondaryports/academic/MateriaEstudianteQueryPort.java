package co.edu.uco.asistenciasuco.application.secondaryports.academic;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.MateriaEstudianteProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaMateriasEstudianteProjection;

import java.util.List;
import java.util.UUID;

public interface MateriaEstudianteQueryPort {

    /** CULM-001 A.2-11: recibe el USUARIO ejecutor; el SP resuelve el estudiante y solo cuenta la matricula inscrita (A). */
    List<MateriaEstudianteProjection> consultarMateriasEstudiante(UUID usuarioEjecutor);

    /**
     * PAG-SERVIDOR lote 1: una pagina de las mismas materias ({@code usp_consultar_materias_estudiante_paginado}), con el codigo de
     * la asignatura y el docente del grupo. La busqueda (sin tildes) y la pagina las resuelve la base.
     */
    PaginaMateriasEstudianteProjection consultarMateriasEstudiantePaginadas(UUID usuarioEjecutor, String busqueda, int pagina, int tamano);
}
