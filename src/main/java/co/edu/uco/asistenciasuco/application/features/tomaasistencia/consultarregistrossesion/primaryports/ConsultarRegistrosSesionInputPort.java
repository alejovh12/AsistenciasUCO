package co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarregistrossesion.primaryports;

import co.edu.uco.asistenciasuco.application.features.asistencia.common.PaginaResultado;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.RegistroSesionFila;
import co.edu.uco.asistenciasuco.application.primaryports.InteractorWithReturn;

import java.util.UUID;

/**
 * PAG-SERVIDOR lote 6: detalle de una sesion del docente titular (estudiantes activos con documento y ultimo registro) con la
 * busqueda y la paginacion resueltas en la base de datos.
 */
public interface ConsultarRegistrosSesionInputPort
        extends InteractorWithReturn<ConsultarRegistrosSesionInputPort.Consulta, PaginaResultado<RegistroSesionFila>> {

    record Consulta(UUID sesionId, String busqueda, Integer pagina, Integer tamano, UUID usuarioEjecutor) {
    }
}
