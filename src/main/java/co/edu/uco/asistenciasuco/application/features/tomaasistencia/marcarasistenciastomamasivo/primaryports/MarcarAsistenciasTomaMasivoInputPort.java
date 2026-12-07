package co.edu.uco.asistenciasuco.application.features.tomaasistencia.marcarasistenciastomamasivo.primaryports;

import co.edu.uco.asistenciasuco.application.primaryports.InteractorWithReturn;

import java.util.UUID;

/**
 * PAG-SERVIDOR lote 6: acciones masivas de la toma resueltas en la base de datos. {@code PRESENTES} marca AN a quien no tiene AN
 * ni EX (las excusas se respetan); {@code FALTANTES} marca SJC a quien no tiene registro. Mismas reglas que el lote de la toma
 * (titularidad y ventana de la sesion); {@code totalRegistros} es la cantidad de estudiantes cambiados.
 */
public interface MarcarAsistenciasTomaMasivoInputPort
        extends InteractorWithReturn<MarcarAsistenciasTomaMasivoInputPort.Comando, MarcarAsistenciasTomaMasivoInputPort.Resultado> {

    record Comando(UUID tomaId, String accion, UUID usuarioEjecutor) {
    }

    record Resultado(UUID idToma, UUID idSesion, int totalRegistros) {
    }
}
