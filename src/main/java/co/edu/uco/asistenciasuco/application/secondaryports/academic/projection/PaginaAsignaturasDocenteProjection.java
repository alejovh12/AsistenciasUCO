package co.edu.uco.asistenciasuco.application.secondaryports.academic.projection;

import java.util.List;

/** PAG-SERVIDOR lote 1: una pagina de los grupos del docente titular y el total de filas que cumplen el filtro. */
public record PaginaAsignaturasDocenteProjection(List<AsignaturaDocenteProjection> grupos, long totalRegistros) {

    public PaginaAsignaturasDocenteProjection {
        grupos = grupos == null ? List.of() : List.copyOf(grupos);
    }
}
