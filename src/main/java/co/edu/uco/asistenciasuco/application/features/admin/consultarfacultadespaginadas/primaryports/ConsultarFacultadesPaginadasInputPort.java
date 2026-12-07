package co.edu.uco.asistenciasuco.application.features.admin.consultarfacultadespaginadas.primaryports;

import co.edu.uco.asistenciasuco.application.features.admin.consultarfacultades.primaryports.dto.FacultadDTO;
import co.edu.uco.asistenciasuco.application.primaryports.InteractorWithReturn;

import java.util.List;
import java.util.UUID;

/**
 * PAG-SERVIDOR lote 3. Admin &gt; Facultades: una pagina de facultades con la busqueda (facultad o decano, sin tildes) y el estado ({@code estaActiva}
 * nulo = todas) resueltos en la base ({@code usp_consultar_facultades_resumen_paginado}). Mismo item que {@code GET /admin/facultades}.
 */
public interface ConsultarFacultadesPaginadasInputPort extends InteractorWithReturn<ConsultarFacultadesPaginadasInputPort.Comando, ConsultarFacultadesPaginadasInputPort.Resultado> {

    record Comando(UUID usuarioEjecutor, String busqueda, Boolean estaActiva, Integer pagina, Integer tamano) {
    }

    record Resultado(List<FacultadDTO> elementos, int numeroPagina, int tamanoPagina, long totalElementos) {
        public Resultado {
            elementos = elementos == null ? List.of() : List.copyOf(elementos);
        }
    }
}
