package co.edu.uco.asistenciasuco.application.features.admin.consultardecanospaginados.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.admin.common.CriteriosPaginaAdmin;
import co.edu.uco.asistenciasuco.application.features.admin.consultardecanos.primaryports.mapper.ConsultarDecanosMapper;
import co.edu.uco.asistenciasuco.application.features.admin.consultardecanos.usecase.mapper.ConsultarDecanosRepositoryMapper;
import co.edu.uco.asistenciasuco.application.features.admin.consultardecanospaginados.usecase.ConsultarDecanosPaginadosUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.DecanoQueryPort;

import java.util.Objects;

/**
 * PAG-SERVIDOR lote 3: normaliza los criterios y delega en la base, que valida el perfil (SEC_001 -&gt; 403) y la pagina (PAG_001),
 * filtra sin tildes y devuelve solo la pagina pedida con el total.
 */
public final class ConsultarDecanosPaginadosUseCaseImpl implements ConsultarDecanosPaginadosUseCase {

    private final DecanoQueryPort queryPort;

    public ConsultarDecanosPaginadosUseCaseImpl(final DecanoQueryPort queryPort) {
        this.queryPort = Objects.requireNonNull(queryPort, "DecanoQueryPort es obligatorio.");
    }

    @Override
    public Resultado execute(final Comando comando) {
        final CriteriosPaginaAdmin criterios = comando == null
                ? CriteriosPaginaAdmin.of(null, null, null, null)
                : CriteriosPaginaAdmin.of(comando.usuarioEjecutor(), comando.busqueda(), comando.pagina(), comando.tamano());
        final var pagina = queryPort.consultarDecanosPaginados(criterios.usuarioEjecutor(), criterios.busqueda(), comando.estaActivo(),
                criterios.pagina(), criterios.tamano());
        return new Resultado(pagina.elementos().stream().map(ConsultarDecanosRepositoryMapper::toDomain).map(ConsultarDecanosMapper::toDTO).toList(),
                criterios.pagina(), criterios.tamano(), pagina.totalRegistros());
    }
}
