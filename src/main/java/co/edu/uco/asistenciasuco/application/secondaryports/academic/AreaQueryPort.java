package co.edu.uco.asistenciasuco.application.secondaryports.academic;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaProjection;
import java.util.UUID;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.AreaProjection;

import java.util.List;

public interface AreaQueryPort {

    List<AreaProjection> consultarAreas();

    /** PAG-SERVIDOR lote 3: una pagina de areas ({@code usp_consultar_areas_paginado}). */
    PaginaProjection<AreaProjection> consultarAreasPaginadas(UUID usuarioEjecutor, String busqueda, int pagina, int tamano);
}
