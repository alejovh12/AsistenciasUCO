package co.edu.uco.asistenciasuco.application.secondaryports.academic;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.FacultadProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.IndicadoresFacultadesProjection;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FacultadQueryPort {

    List<FacultadProjection> consultarFacultades();

    Optional<FacultadProjection> consultarFacultadPorId(UUID idFacultad);

    /** PAG-SERVIDOR lote 3: una pagina de facultades ({@code usp_consultar_facultades_resumen_paginado}); {@code estaActiva} nulo = todas. */
    PaginaProjection<FacultadProjection> consultarFacultadesPaginadas(UUID usuarioEjecutor, String busqueda, Boolean estaActiva,
                                                                      int pagina, int tamano);

    /** E2E P3 F5: total, activas, inactivas y con decano en una fila ({@code usp_consultar_indicadores_facultades}); solo el administrador. */
    IndicadoresFacultadesProjection consultarIndicadoresFacultades(UUID usuarioEjecutor);
}
