package co.edu.uco.asistenciasuco.application.features.admin.consultardecanospaginados.primaryports;

import co.edu.uco.asistenciasuco.application.features.admin.consultardecanos.primaryports.dto.DecanoDTO;
import co.edu.uco.asistenciasuco.application.primaryports.InteractorWithReturn;

import java.util.List;
import java.util.UUID;

/**
 * PAG-SERVIDOR lote 3. Admin &gt; Decanos e inicio del administrador: una pagina de decanos con la busqueda (nombres, facultad o documento, sin tildes) y
 * el estado ({@code estaActivo} nulo = todos) resueltos en la base ({@code usp_consultar_decanos_paginado}). Mismo item que
 * {@code GET /admin/decanos}.
 */
public interface ConsultarDecanosPaginadosInputPort extends InteractorWithReturn<ConsultarDecanosPaginadosInputPort.Comando, ConsultarDecanosPaginadosInputPort.Resultado> {

    record Comando(UUID usuarioEjecutor, String busqueda, Boolean estaActivo, Integer pagina, Integer tamano) {
    }

    record Resultado(List<DecanoDTO> elementos, int numeroPagina, int tamanoPagina, long totalElementos) {
        public Resultado {
            elementos = elementos == null ? List.of() : List.copyOf(elementos);
        }
    }
}
