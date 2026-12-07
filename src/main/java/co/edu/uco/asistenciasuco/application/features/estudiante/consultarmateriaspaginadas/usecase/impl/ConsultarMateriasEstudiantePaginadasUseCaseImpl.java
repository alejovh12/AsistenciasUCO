package co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase.impl;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.usecase.impl.IndicadoresMateriasEstudiante;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.usecase.mapper.ConsultarMateriasEstudianteRepositoryMapper;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase.ConsultarMateriasEstudiantePaginadasUseCase;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase.domain.ConsultarMateriasEstudiantePaginadasDomain;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase.domain.MateriasEstudiantePaginaDomain;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.HorasProgramadasEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.MateriaEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaMateriasEstudianteProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.ResumenAsistenciaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;

import java.util.Objects;

/**
 * PAG-SERVIDOR lote 1: "Mis materias" del estudiante. Mismas reglas que {@code GET /estudiante/materias} (403 ACC_APP_004 sin
 * estudiante; mismas filas e indicadores), pero la base busca sin tildes y devuelve solo la pagina pedida con el total.
 */
public final class ConsultarMateriasEstudiantePaginadasUseCaseImpl implements ConsultarMateriasEstudiantePaginadasUseCase {

    private final InstitutionalScopePort scopePort;
    private final MateriaEstudianteQueryPort queryPort;
    private final IndicadoresMateriasEstudiante indicadores;

    public ConsultarMateriasEstudiantePaginadasUseCaseImpl(final InstitutionalScopePort scopePort, final MateriaEstudianteQueryPort queryPort,
                                                           final ResumenAsistenciaQueryPort resumenPort,
                                                           final HorasProgramadasEstudianteQueryPort horasProgramadasPort) {
        this.scopePort = Objects.requireNonNull(scopePort, "InstitutionalScopePort es obligatorio.");
        this.queryPort = Objects.requireNonNull(queryPort, "MateriaEstudianteQueryPort es obligatorio.");
        this.indicadores = new IndicadoresMateriasEstudiante(resumenPort, horasProgramadasPort);
    }

    @Override
    public MateriasEstudiantePaginaDomain execute(final ConsultarMateriasEstudiantePaginadasDomain domain) {
        scopePort.findEstudianteIdByUsuario(domain.actorUsuarioId())
                .orElseThrow(() -> new ForbiddenException(MensajeUsuarioErrorCode.ACC_APP_004));
        final PaginaMateriasEstudianteProjection pagina = queryPort.consultarMateriasEstudiantePaginadas(domain.actorUsuarioId(),
                domain.busqueda(), domain.pagina(), domain.tamano());
        return new MateriasEstudiantePaginaDomain(
                indicadores.completar(domain.actorUsuarioId(), pagina.materias().stream()
                        .map(ConsultarMateriasEstudianteRepositoryMapper::toDomain).toList()),
                pagina.totalRegistros());
    }
}
