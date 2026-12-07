package co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase;

import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase.domain.ConsultarMateriasEstudiantePaginadasDomain;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase.domain.MateriasEstudiantePaginaDomain;

public interface ConsultarMateriasEstudiantePaginadasUseCase {

    MateriasEstudiantePaginaDomain execute(ConsultarMateriasEstudiantePaginadasDomain domain);
}
