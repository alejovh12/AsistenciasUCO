package co.edu.uco.asistenciasuco.application.features.admin.consultarareaspaginadas.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.admin.common.CriteriosPaginaAdmin;
import co.edu.uco.asistenciasuco.application.features.admin.consultarareas.primaryports.mapper.ConsultarAreasMapper;
import co.edu.uco.asistenciasuco.application.features.admin.consultarareas.usecase.mapper.ConsultarAreasRepositoryMapper;
import co.edu.uco.asistenciasuco.application.features.admin.consultarareaspaginadas.usecase.ConsultarAreasPaginadasUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.AreaQueryPort;

import java.util.Objects;

/**
 * PAG-SERVIDOR lote 3: normaliza los criterios y delega en la base, que valida el perfil (SEC_001 -&gt; 403) y la pagina (PAG_001),
 * filtra sin tildes y devuelve solo la pagina pedida con el total.
 */
public final class ConsultarAreasPaginadasUseCaseImpl implements ConsultarAreasPaginadasUseCase {

    private final AreaQueryPort queryPort;

    public ConsultarAreasPaginadasUseCaseImpl(final AreaQueryPort queryPort) {
        this.queryPort = Objects.requireNonNull(queryPort, "AreaQueryPort es obligatorio.");
    }

    @Override
    public Resultado execute(final Comando comando) {
        final CriteriosPaginaAdmin criterios = comando == null
                ? CriteriosPaginaAdmin.of(null, null, null, null)
                : CriteriosPaginaAdmin.of(comando.usuarioEjecutor(), comando.busqueda(), comando.pagina(), comando.tamano());
        final var pagina = queryPort.consultarAreasPaginadas(criterios.usuarioEjecutor(), criterios.busqueda(),
                criterios.pagina(), criterios.tamano());
        return new Resultado(pagina.elementos().stream().map(ConsultarAreasRepositoryMapper::toDomain).map(ConsultarAreasMapper::toDTO).toList(),
                criterios.pagina(), criterios.tamano(), pagina.totalRegistros());
    }
}
