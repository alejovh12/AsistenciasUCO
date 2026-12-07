package co.edu.uco.asistenciasuco.application.secondaryports.academic;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaProjection;
import java.util.UUID;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.DecanoProjection;

import java.util.List;

public interface DecanoQueryPort {

    List<DecanoProjection> consultarDecanos();

    /** PAG-SERVIDOR lote 3: una pagina de decanos ({@code usp_consultar_decanos_paginado}); {@code estaActivo} nulo = todos. */
    PaginaProjection<DecanoProjection> consultarDecanosPaginados(UUID usuarioEjecutor, String busqueda, Boolean estaActivo,
                                                                 int pagina, int tamano);
}
