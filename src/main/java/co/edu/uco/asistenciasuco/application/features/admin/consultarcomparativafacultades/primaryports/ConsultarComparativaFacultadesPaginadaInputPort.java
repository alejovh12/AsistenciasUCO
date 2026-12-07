package co.edu.uco.asistenciasuco.application.features.admin.consultarcomparativafacultades.primaryports;

import co.edu.uco.asistenciasuco.application.features.admin.consultarcomparativafacultades.primaryports.dto.ComparativaFacultadDTO;
import co.edu.uco.asistenciasuco.application.features.admin.consultarcomparativafacultades.primaryports.dto.ConsultarComparativaFacultadesDTO;
import co.edu.uco.asistenciasuco.application.features.common.dto.PaginaEnMemoriaDTO;

/** PAG-SERVIDOR lote 5: una pagina de la comparativa de facultades de la institucion del administrador (HU139). */
public interface ConsultarComparativaFacultadesPaginadaInputPort {

    PaginaEnMemoriaDTO<ComparativaFacultadDTO> execute(ConsultarComparativaFacultadesDTO dto, int pagina, int tamano);
}
