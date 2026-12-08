package co.edu.uco.asistenciasuco.application.features.tomaasistencia.common;

import java.util.List;
import java.util.UUID;

/**
 * PAG-SERVIDOR lote 6: fila del resumen paginado de la sesion ({@code usp_consultar_resumen_tomas_sesion_paginado}): el mismo
 * resumen por estudiante mas su estado en cada toma de la sesion, en orden de toma ({@code estado} nulo sin registro).
 */
public record ResumenTomasSesionPaginadaFila(ResumenTomasSesionFila resumen, List<EstadoEnToma> estadosTomas) {

    public ResumenTomasSesionPaginadaFila {
        estadosTomas = estadosTomas == null ? List.of() : List.copyOf(estadosTomas);
    }

    public record EstadoEnToma(UUID idToma, String estado) {
    }
}
