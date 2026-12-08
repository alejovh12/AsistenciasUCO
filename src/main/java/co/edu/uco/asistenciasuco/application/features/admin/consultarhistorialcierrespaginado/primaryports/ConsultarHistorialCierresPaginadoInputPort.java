package co.edu.uco.asistenciasuco.application.features.admin.consultarhistorialcierrespaginado.primaryports;

import co.edu.uco.asistenciasuco.application.features.admin.consultarhistorialcierres.primaryports.dto.CierrePeriodoReporteDTO;
import co.edu.uco.asistenciasuco.application.primaryports.InteractorWithReturn;

import java.util.List;
import java.util.UUID;

/**
 * PAG-SERVIDOR lote 4. Historial de cierres masivos (F-ADM-006): una pagina, la mas reciente primero
 * ({@code usp_consultar_historial_cierres_masivos_paginado}). Mismo item que {@code GET /admin/cierre-masivo/historial}.
 */
public interface ConsultarHistorialCierresPaginadoInputPort extends InteractorWithReturn<ConsultarHistorialCierresPaginadoInputPort.Comando,
        ConsultarHistorialCierresPaginadoInputPort.Resultado> {

    record Comando(UUID usuarioEjecutor, Integer pagina, Integer tamano) {
    }

    record Resultado(List<CierrePeriodoReporteDTO> elementos, int numeroPagina, int tamanoPagina, long totalElementos) {
        public Resultado {
            elementos = elementos == null ? List.of() : List.copyOf(elementos);
        }
    }
}
