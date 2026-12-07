package co.edu.uco.asistenciasuco.application.secondaryports.academic.projection;

import java.util.List;

/** PAG-SERVIDOR: una pagina de filas leida de un SP {@code *_paginado} y el total de filas que cumplen el filtro. */
public record PaginaProjection<T>(List<T> elementos, long totalRegistros) {

    public PaginaProjection {
        elementos = elementos == null ? List.of() : List.copyOf(elementos);
    }
}
