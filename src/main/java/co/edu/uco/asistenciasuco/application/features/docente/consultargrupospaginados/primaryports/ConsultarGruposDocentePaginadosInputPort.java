package co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports;

import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.dto.ConsultarGruposDocentePaginadosDTO;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.dto.GruposDocentePaginaDTO;

/** PAG-SERVIDOR lote 1: una pagina de los grupos del docente titular, filtrada y paginada en la base. */
public interface ConsultarGruposDocentePaginadosInputPort {

    GruposDocentePaginaDTO execute(ConsultarGruposDocentePaginadosDTO dto);
}
