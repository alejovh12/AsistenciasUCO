package co.edu.uco.asistenciasuco.application.features.asistencia.consultarasistenciasporgrupo.usecase.mapper;

import co.edu.uco.asistenciasuco.application.features.asistencia.consultarasistenciasporgrupo.usecase.domain.ConsultarAsistenciasPorGrupoDomain;
import co.edu.uco.asistenciasuco.application.features.asistencia.consultarasistenciasporgrupo.usecase.entity.AsistenciaConsultadaEntity;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.dto.ConsultarAsistenciasPorGrupoRepositoryDTO;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.AsistenciaRepositoryProjection;
import co.edu.uco.asistenciasuco.crosscutting.exception.CrosscuttingException;
import co.edu.uco.asistenciasuco.crosscutting.util.ObjectHelper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Mapper entre el caso de uso y el contrato del puerto secundario.
 */
public final class ConsultarAsistenciasPorGrupoRepositoryMapper {

    private static final Logger LOGGER = LoggerFactory.getLogger(ConsultarAsistenciasPorGrupoRepositoryMapper.class);

    /**
     * TD-045: codigos historicos de {@code RazonCausa} que son estados de matricula (cancelada por voluntad propia o por
     * inasistencia), no estados de asistencia. Ninguna escritura vigente los produce; si un dato historico los trae, esa fila
     * no es una asistencia y se omite sin tumbar el listado del grupo. Cualquier otro estado fuera de AN/SJC/EX sigue
     * fallando cerrado en {@link AsistenciaConsultadaEntity} (DR-006): la lectura no se relaja por suposicion.
     */
    static final Set<String> CODIGOS_HISTORICOS_DE_MATRICULA = Set.of("CPI", "CPVP");

    private ConsultarAsistenciasPorGrupoRepositoryMapper() {
    }

    public static ConsultarAsistenciasPorGrupoRepositoryDTO toRepositoryDTO(
            final ConsultarAsistenciasPorGrupoDomain domain
    ) {
        if (ObjectHelper.isNull(domain)) {
            throw new CrosscuttingException("El dominio para consultar asistencias por grupo es obligatorio.");
        }

        return new ConsultarAsistenciasPorGrupoRepositoryDTO(
                domain.getGrupo(),
                domain.getSesion(),
                domain.getUsuarioEjecutor()
        );
    }

    public static List<AsistenciaConsultadaEntity> toUseCaseEntities(final List<AsistenciaRepositoryProjection> entities) {
        if (ObjectHelper.isNull(entities)) {
            return List.of();
        }

        final List<AsistenciaConsultadaEntity> resultado = new ArrayList<>();

        for (final AsistenciaRepositoryProjection entity : entities) {
            if (esCodigoHistoricoDeMatricula(entity.getEstado())) {
                LOGGER.warn("TD-045: se omite el detalle de asistencia {} con el codigo historico de matricula {}.",
                        entity.getAsistencia(), entity.getEstado());
                continue;
            }
            resultado.add(new AsistenciaConsultadaEntity(
                    entity.getAsistencia(),
                    entity.getEstudiante(),
                    entity.getGrupo(),
                    entity.getSesion(),
                    entity.isPresente(),
                    entity.getEstado(),
                    entity.getObservacion()
            ));
        }

        return resultado;
    }

    private static boolean esCodigoHistoricoDeMatricula(final String estado) {
        return estado != null && CODIGOS_HISTORICOS_DE_MATRICULA.contains(estado.trim().toUpperCase(Locale.ROOT));
    }
}
