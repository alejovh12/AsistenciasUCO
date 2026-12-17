package co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.mapper;

import co.edu.uco.asistenciasuco.application.features.docente.consultarasignaturas.primaryports.mapper.ConsultarAsignaturasDocenteMapper;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.dto.ConsultarGruposDocentePaginadosDTO;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.dto.GruposDocentePaginaDTO;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.usecase.domain.ConsultarGruposDocentePaginadosDomain;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.usecase.domain.GruposDocentePaginaDomain;

public final class ConsultarGruposDocentePaginadosMapper {

    private ConsultarGruposDocentePaginadosMapper() {
    }

    public static ConsultarGruposDocentePaginadosDomain toDomain(final ConsultarGruposDocentePaginadosDTO dto) {
        return ConsultarGruposDocentePaginadosDomain.of(
                dto == null ? null : dto.actorUsuarioId(),
                dto == null ? null : dto.busqueda(),
                dto == null ? null : dto.idTipoPrograma(),
                dto == null ? null : dto.idGrupo(),
                dto == null ? null : dto.soloPeriodoVigente(),
                dto == null ? null : dto.pagina(),
                dto == null ? null : dto.tamano());
    }

    public static GruposDocentePaginaDTO toDTO(final GruposDocentePaginaDomain domain) {
        return new GruposDocentePaginaDTO(
                domain.grupos().stream().map(ConsultarAsignaturasDocenteMapper::toDTO).toList(),
                domain.totalRegistros());
    }
}
