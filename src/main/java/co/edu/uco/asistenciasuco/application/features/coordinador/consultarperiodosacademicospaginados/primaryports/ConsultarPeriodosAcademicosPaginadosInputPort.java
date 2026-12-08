package co.edu.uco.asistenciasuco.application.features.coordinador.consultarperiodosacademicospaginados.primaryports;

import co.edu.uco.asistenciasuco.application.features.coordinador.consultarperiodosacademicos.primaryports.dto.PeriodoAcademicoDTO;
import co.edu.uco.asistenciasuco.application.primaryports.InteractorWithReturn;

import java.util.List;
import java.util.UUID;

/**
 * PAG-SERVIDOR lote 4. Periodos academicos (administrador, decano y coordinador): una pagina con la busqueda (codigo o nombre, sin
 * tildes) y el estado (PLANEACION, ACTIVO, CERRADO) resueltos en la base ({@code usp_consultar_periodos_academicos_consulta_paginado}),
 * la mas reciente primero. Mismo item que {@code GET /coordinador/periodos-academicos}.
 */
public interface ConsultarPeriodosAcademicosPaginadosInputPort extends InteractorWithReturn<ConsultarPeriodosAcademicosPaginadosInputPort.Comando,
        ConsultarPeriodosAcademicosPaginadosInputPort.Resultado> {

    record Comando(UUID usuarioEjecutor, String busqueda, String estado, Integer pagina, Integer tamano) {
    }

    record Resultado(List<PeriodoAcademicoDTO> elementos, int numeroPagina, int tamanoPagina, long totalElementos) {
        public Resultado {
            elementos = elementos == null ? List.of() : List.copyOf(elementos);
        }
    }
}
