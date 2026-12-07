package co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports;

import co.edu.uco.asistenciasuco.application.features.common.dto.PaginaEnMemoriaDTO;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.dto.ComparativaProgramaDTO;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.dto.ConsultarComparativaProgramasDTO;

/** PAG-SERVIDOR lote 5: una pagina de la comparativa de programas de la facultad del decano (HU103). */
public interface ConsultarComparativaProgramasPaginadaInputPort {

    PaginaEnMemoriaDTO<ComparativaProgramaDTO> execute(ConsultarComparativaProgramasDTO dto, int pagina, int tamano);
}
