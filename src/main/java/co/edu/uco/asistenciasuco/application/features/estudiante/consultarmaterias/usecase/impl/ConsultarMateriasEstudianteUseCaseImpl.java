package co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.usecase.impl;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.usecase.ConsultarMateriasEstudianteUseCase;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.usecase.domain.MateriaEstudianteDomain;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.usecase.mapper.ConsultarMateriasEstudianteRepositoryMapper;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.HorasProgramadasEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.MateriaEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.ResumenAsistenciaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Materias del estudiante autenticado, con indicadores de asistencia y carga horaria por grupo
 * ({@link IndicadoresMateriasEstudiante}, compartido con la consulta paginada de PAG-SERVIDOR lote 1).
 */
public final class ConsultarMateriasEstudianteUseCaseImpl implements ConsultarMateriasEstudianteUseCase {

    private final InstitutionalScopePort scopePort;
    private final MateriaEstudianteQueryPort queryPort;
    private final IndicadoresMateriasEstudiante indicadores;

    /** Sin horas programadas: las materias salen con la carga horaria en nulo. */
    public ConsultarMateriasEstudianteUseCaseImpl(final InstitutionalScopePort scopePort, final MateriaEstudianteQueryPort queryPort,
                                                  final ResumenAsistenciaQueryPort resumenPort) {
        this(scopePort, queryPort, resumenPort, usuario -> List.of());
    }

    public ConsultarMateriasEstudianteUseCaseImpl(final InstitutionalScopePort scopePort, final MateriaEstudianteQueryPort queryPort,
                                                  final ResumenAsistenciaQueryPort resumenPort,
                                                  final HorasProgramadasEstudianteQueryPort horasProgramadasPort) {
        this.scopePort = Objects.requireNonNull(scopePort);
        this.queryPort = Objects.requireNonNull(queryPort);
        this.indicadores = new IndicadoresMateriasEstudiante(resumenPort, horasProgramadasPort);
    }

    @Override
    public List<MateriaEstudianteDomain> execute(final UUID actorUsuarioId) {
        // CULM-001 A.2-11: sin estudiante, 403; el SP recibe el usuario y solo devuelve matriculas inscritas (A).
        scopePort.findEstudianteIdByUsuario(actorUsuarioId)
                .orElseThrow(() -> new ForbiddenException(MensajeUsuarioErrorCode.ACC_APP_004));
        return indicadores.completar(actorUsuarioId, queryPort.consultarMateriasEstudiante(actorUsuarioId).stream()
                .map(ConsultarMateriasEstudianteRepositoryMapper::toDomain)
                .toList());
    }
}
