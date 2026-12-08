package co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarresumensesionpaginado.primaryports;

import co.edu.uco.asistenciasuco.application.features.asistencia.common.PaginaResultado;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.ResumenTomasSesionPaginadaFila;
import co.edu.uco.asistenciasuco.application.primaryports.InteractorWithReturn;

import java.util.UUID;

/**
 * PAG-SERVIDOR lote 6: resumen de la sesion por estudiante (minutos, estado y estado en cada toma) con la busqueda y la
 * paginacion resueltas en la base de datos. Solo el docente titular.
 */
public interface ConsultarResumenTomasSesionPaginadoInputPort
        extends InteractorWithReturn<ConsultarResumenTomasSesionPaginadoInputPort.Consulta, PaginaResultado<ResumenTomasSesionPaginadaFila>> {

    record Consulta(UUID sesionId, String busqueda, Integer pagina, Integer tamano, UUID usuarioEjecutor) {
    }
}
