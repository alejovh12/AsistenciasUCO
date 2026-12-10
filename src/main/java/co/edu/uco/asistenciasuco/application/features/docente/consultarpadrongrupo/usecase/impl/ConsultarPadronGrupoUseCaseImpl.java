package co.edu.uco.asistenciasuco.application.features.docente.consultarpadrongrupo.usecase.impl;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.docente.consultarpadrongrupo.usecase.ConsultarPadronGrupoUseCase;
import co.edu.uco.asistenciasuco.application.features.docente.consultarpadrongrupo.usecase.domain.ConsultarPadronGrupoDomain;
import co.edu.uco.asistenciasuco.application.features.docente.consultarpadrongrupo.usecase.domain.PadronGrupoPaginaDomain;
import co.edu.uco.asistenciasuco.application.features.docente.consultarpadrongrupo.usecase.mapper.ConsultarPadronGrupoRepositoryMapper;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.PadronGrupoQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.PadronGrupoPaginaProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;

import java.util.Objects;

/**
 * Padron paginado del grupo. CIERRE-W1A: ruta del docente titular; PAG-SERVIDOR lote 2: tambien la del coordinador
 * ({@code GET /api/v1/coordinador/grupos/{grupoId}/estudiantes}). Application exige un docente titular del grupo o un
 * coordinador con el grupo en su programa (defensa adicional); el SP valida ademas el ambito antes de leer filas (al
 * coordinador solo le devuelve estudiantes de sus programas; grupo ajeno o inexistente: SEC_002 -> 403) y resuelve busqueda,
 * orden y paginacion. El catalogo de acceso limita cada ruta a su rol.
 */
public final class ConsultarPadronGrupoUseCaseImpl implements ConsultarPadronGrupoUseCase {

    private final InstitutionalScopePort scopePort;
    private final PadronGrupoQueryPort queryPort;

    public ConsultarPadronGrupoUseCaseImpl(final InstitutionalScopePort scopePort, final PadronGrupoQueryPort queryPort) {
        this.scopePort = Objects.requireNonNull(scopePort, "InstitutionalScopePort es obligatorio.");
        this.queryPort = Objects.requireNonNull(queryPort, "PadronGrupoQueryPort es obligatorio.");
    }

    @Override
    public PadronGrupoPaginaDomain execute(final ConsultarPadronGrupoDomain domain) {
        if (!puedeConsultar(domain)) {
            // E2E F7: el texto de titularidad es del docente; al coordinador (u otro perfil) se le da el rechazo de acceso al grupo.
            throw new ForbiddenException(scopePort.findDocenteIdByUsuario(domain.usuarioEjecutor()).isPresent()
                    ? MensajeUsuarioErrorCode.ACC_APP_001 : MensajeUsuarioErrorCode.ACC_APP_017);
        }
        final PadronGrupoPaginaProjection pagina = queryPort.consultarPadronPagina(
                domain.grupoId(), domain.usuarioEjecutor(), domain.pagina(), domain.tamano(), domain.busqueda());
        return new PadronGrupoPaginaDomain(
                pagina.estudiantes().stream().map(ConsultarPadronGrupoRepositoryMapper::toDomain).toList(),
                domain.pagina(), domain.tamano(), pagina.totalRegistros());
    }

    /** Docente titular del grupo o coordinador con el grupo en su programa; cualquier otro perfil no consulta. */
    private boolean puedeConsultar(final ConsultarPadronGrupoDomain domain) {
        if (scopePort.findDocenteIdByUsuario(domain.usuarioEjecutor()).isPresent()) {
            return scopePort.canDocenteAccessGrupo(domain.usuarioEjecutor(), domain.grupoId());
        }
        return scopePort.findCoordinadorIdByUsuario(domain.usuarioEjecutor()).isPresent()
                && scopePort.canCoordinadorAccessGrupo(domain.usuarioEjecutor(), domain.grupoId());
    }
}
