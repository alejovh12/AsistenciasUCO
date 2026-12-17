package co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.usecase.impl;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.docente.consultarasignaturas.usecase.mapper.ConsultarAsignaturasDocenteRepositoryMapper;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.usecase.ConsultarGruposDocentePaginadosUseCase;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.usecase.domain.ConsultarGruposDocentePaginadosDomain;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.usecase.domain.GruposDocentePaginaDomain;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.AsignaturaDocenteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaAsignaturasDocenteProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;

import java.util.Objects;

/**
 * PAG-SERVIDOR lote 1: "Mis grupos" del docente. Como {@code GET /docente/asignaturas}, un usuario que no es docente institucional
 * recibe 403 (ACC_APP_003); la base filtra por titularidad, busca sin tildes y devuelve solo la pagina pedida con el total.
 */
public final class ConsultarGruposDocentePaginadosUseCaseImpl implements ConsultarGruposDocentePaginadosUseCase {

    private final InstitutionalScopePort scopePort;
    private final AsignaturaDocenteQueryPort queryPort;

    public ConsultarGruposDocentePaginadosUseCaseImpl(final InstitutionalScopePort scopePort, final AsignaturaDocenteQueryPort queryPort) {
        this.scopePort = Objects.requireNonNull(scopePort, "InstitutionalScopePort es obligatorio.");
        this.queryPort = Objects.requireNonNull(queryPort, "AsignaturaDocenteQueryPort es obligatorio.");
    }

    @Override
    public GruposDocentePaginaDomain execute(final ConsultarGruposDocentePaginadosDomain domain) {
        scopePort.findDocenteIdByUsuario(domain.actorUsuarioId())
                .orElseThrow(() -> new ForbiddenException(MensajeUsuarioErrorCode.ACC_APP_003));
        final PaginaAsignaturasDocenteProjection pagina = queryPort.consultarAsignaturasDocentePaginadas(domain.actorUsuarioId(),
                domain.busqueda(), domain.idTipoPrograma(), domain.idGrupo(), domain.soloPeriodoVigente(), domain.pagina(), domain.tamano());
        return new GruposDocentePaginaDomain(
                pagina.grupos().stream().map(ConsultarAsignaturasDocenteRepositoryMapper::toDomain).toList(),
                pagina.totalRegistros());
    }
}
