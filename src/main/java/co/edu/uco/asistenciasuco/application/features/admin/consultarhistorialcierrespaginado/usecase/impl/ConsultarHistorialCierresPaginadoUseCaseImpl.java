package co.edu.uco.asistenciasuco.application.features.admin.consultarhistorialcierrespaginado.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.admin.common.CriteriosPaginaAdmin;
import co.edu.uco.asistenciasuco.application.features.admin.consultarhistorialcierres.primaryports.mapper.ConsultarHistorialCierresMasivosMapper;
import co.edu.uco.asistenciasuco.application.features.admin.consultarhistorialcierres.usecase.mapper.HistorialCierreRepositoryMapper;
import co.edu.uco.asistenciasuco.application.features.admin.consultarhistorialcierrespaginado.usecase.ConsultarHistorialCierresPaginadoUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.HistorialCierrePeriodoQueryPort;

import java.util.Objects;

/** PAG-SERVIDOR lote 4: delega la pagina en la base (perfil SEC_001 -&gt; 403, pagina PAG_001 -&gt; 400) y mapea como la lista completa. */
public final class ConsultarHistorialCierresPaginadoUseCaseImpl implements ConsultarHistorialCierresPaginadoUseCase {

    private final HistorialCierrePeriodoQueryPort queryPort;

    public ConsultarHistorialCierresPaginadoUseCaseImpl(final HistorialCierrePeriodoQueryPort queryPort) {
        this.queryPort = Objects.requireNonNull(queryPort, "HistorialCierrePeriodoQueryPort es obligatorio.");
    }

    @Override
    public Resultado execute(final Comando comando) {
        final CriteriosPaginaAdmin criterios = comando == null
                ? CriteriosPaginaAdmin.of(null, null, null, null)
                : CriteriosPaginaAdmin.of(comando.usuarioEjecutor(), null, comando.pagina(), comando.tamano());
        final var pagina = queryPort.consultarHistorialCierresPaginado(criterios.usuarioEjecutor(), criterios.pagina(), criterios.tamano());
        return new Resultado(pagina.elementos().stream().map(HistorialCierreRepositoryMapper::toDomain)
                .map(ConsultarHistorialCierresMasivosMapper::toDTO).toList(), criterios.pagina(), criterios.tamano(), pagina.totalRegistros());
    }
}
