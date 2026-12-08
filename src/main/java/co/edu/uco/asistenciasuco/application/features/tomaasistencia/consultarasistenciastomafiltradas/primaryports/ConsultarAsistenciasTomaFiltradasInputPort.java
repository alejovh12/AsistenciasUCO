package co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarasistenciastomafiltradas.primaryports;

import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.AsistenciasTomaFiltradas;
import co.edu.uco.asistenciasuco.application.primaryports.InteractorWithReturn;

import java.util.UUID;

/**
 * PAG-SERVIDOR lote 6: toma de asistencia con el filtro por estado, la busqueda, la paginacion y los conteos resueltos en la base
 * de datos ({@code estado}: TODOS, AN, SJC, EX, SIN o POR_VALIDAR; nulo = todos).
 */
public interface ConsultarAsistenciasTomaFiltradasInputPort
        extends InteractorWithReturn<ConsultarAsistenciasTomaFiltradasInputPort.Consulta, AsistenciasTomaFiltradas> {

    record Consulta(UUID tomaId, String estado, String busqueda, Integer pagina, Integer tamano, UUID usuarioEjecutor) {
    }
}
