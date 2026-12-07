package co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.interactor;

import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.ConsultarMateriasEstudiantePaginadasInputPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.dto.ConsultarMateriasEstudiantePaginadasDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.dto.MateriasEstudiantePaginaDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.mapper.ConsultarMateriasEstudiantePaginadasMapper;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase.ConsultarMateriasEstudiantePaginadasUseCase;

import java.util.Objects;

public final class ConsultarMateriasEstudiantePaginadasInteractor implements ConsultarMateriasEstudiantePaginadasInputPort {

    private final ConsultarMateriasEstudiantePaginadasUseCase useCase;

    public ConsultarMateriasEstudiantePaginadasInteractor(final ConsultarMateriasEstudiantePaginadasUseCase useCase) {
        this.useCase = Objects.requireNonNull(useCase, "El caso de uso es obligatorio.");
    }

    @Override
    public MateriasEstudiantePaginaDTO execute(final ConsultarMateriasEstudiantePaginadasDTO dto) {
        return ConsultarMateriasEstudiantePaginadasMapper.toDTO(useCase.execute(ConsultarMateriasEstudiantePaginadasMapper.toDomain(dto)));
    }
}
