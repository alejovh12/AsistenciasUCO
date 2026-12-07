package co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports;

import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.dto.ConsultarMateriasEstudiantePaginadasDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.dto.MateriasEstudiantePaginaDTO;

/** PAG-SERVIDOR lote 1: una pagina de las materias del estudiante, buscada y paginada en la base. */
public interface ConsultarMateriasEstudiantePaginadasInputPort {

    MateriasEstudiantePaginaDTO execute(ConsultarMateriasEstudiantePaginadasDTO dto);
}
