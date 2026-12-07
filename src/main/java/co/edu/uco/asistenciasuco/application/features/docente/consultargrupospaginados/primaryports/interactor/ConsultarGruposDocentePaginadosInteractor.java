package co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.interactor;

import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.ConsultarGruposDocentePaginadosInputPort;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.dto.ConsultarGruposDocentePaginadosDTO;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.dto.GruposDocentePaginaDTO;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.mapper.ConsultarGruposDocentePaginadosMapper;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.usecase.ConsultarGruposDocentePaginadosUseCase;

import java.util.Objects;

public final class ConsultarGruposDocentePaginadosInteractor implements ConsultarGruposDocentePaginadosInputPort {

    private final ConsultarGruposDocentePaginadosUseCase useCase;

    public ConsultarGruposDocentePaginadosInteractor(final ConsultarGruposDocentePaginadosUseCase useCase) {
        this.useCase = Objects.requireNonNull(useCase, "El caso de uso es obligatorio.");
    }

    @Override
    public GruposDocentePaginaDTO execute(final ConsultarGruposDocentePaginadosDTO dto) {
        return ConsultarGruposDocentePaginadosMapper.toDTO(useCase.execute(ConsultarGruposDocentePaginadosMapper.toDomain(dto)));
    }
}
