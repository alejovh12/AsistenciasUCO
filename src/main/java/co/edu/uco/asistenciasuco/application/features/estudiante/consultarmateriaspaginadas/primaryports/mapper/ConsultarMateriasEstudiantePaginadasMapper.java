package co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.mapper;

import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.primaryports.mapper.ConsultarMateriasEstudianteMapper;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.dto.ConsultarMateriasEstudiantePaginadasDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.dto.MateriasEstudiantePaginaDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase.domain.ConsultarMateriasEstudiantePaginadasDomain;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase.domain.MateriasEstudiantePaginaDomain;

public final class ConsultarMateriasEstudiantePaginadasMapper {

    private ConsultarMateriasEstudiantePaginadasMapper() {
    }

    public static ConsultarMateriasEstudiantePaginadasDomain toDomain(final ConsultarMateriasEstudiantePaginadasDTO dto) {
        return ConsultarMateriasEstudiantePaginadasDomain.of(
                dto == null ? null : dto.actorUsuarioId(),
                dto == null ? null : dto.busqueda(),
                dto == null ? null : dto.pagina(),
                dto == null ? null : dto.tamano());
    }

    public static MateriasEstudiantePaginaDTO toDTO(final MateriasEstudiantePaginaDomain domain) {
        return new MateriasEstudiantePaginaDTO(
                domain.materias().stream().map(ConsultarMateriasEstudianteMapper::toDTO).toList(),
                domain.totalRegistros());
    }
}
