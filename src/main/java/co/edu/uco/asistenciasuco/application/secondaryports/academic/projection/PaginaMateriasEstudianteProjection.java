package co.edu.uco.asistenciasuco.application.secondaryports.academic.projection;

import java.util.List;

/** PAG-SERVIDOR lote 1: una pagina de las materias del estudiante y el total de filas que cumplen la busqueda. */
public record PaginaMateriasEstudianteProjection(List<MateriaEstudianteProjection> materias, long totalRegistros) {

    public PaginaMateriasEstudianteProjection {
        materias = materias == null ? List.of() : List.copyOf(materias);
    }
}
