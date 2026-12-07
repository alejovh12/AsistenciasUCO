package co.edu.uco.asistenciasuco.application.features.admin.consultarareaspaginadas.primaryports;

import co.edu.uco.asistenciasuco.application.features.admin.consultarareas.primaryports.dto.AreaDTO;
import co.edu.uco.asistenciasuco.application.primaryports.InteractorWithReturn;

import java.util.List;
import java.util.UUID;

/**
 * PAG-SERVIDOR lote 3. Areas de conocimiento (catalogo de solo consulta): una pagina con la busqueda (codigo o nombre, sin tildes) resuelta en la base
 * ({@code usp_consultar_areas_paginado}). Mismo item que {@code GET /admin/areas}.
 */
public interface ConsultarAreasPaginadasInputPort extends InteractorWithReturn<ConsultarAreasPaginadasInputPort.Comando, ConsultarAreasPaginadasInputPort.Resultado> {

    record Comando(UUID usuarioEjecutor, String busqueda, Integer pagina, Integer tamano) {
    }

    record Resultado(List<AreaDTO> elementos, int numeroPagina, int tamanoPagina, long totalElementos) {
        public Resultado {
            elementos = elementos == null ? List.of() : List.copyOf(elementos);
        }
    }
}
