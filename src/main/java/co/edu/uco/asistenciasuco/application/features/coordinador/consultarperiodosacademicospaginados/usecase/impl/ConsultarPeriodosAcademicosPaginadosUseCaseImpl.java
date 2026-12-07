package co.edu.uco.asistenciasuco.application.features.coordinador.consultarperiodosacademicospaginados.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.admin.common.CriteriosPaginaAdmin;
import co.edu.uco.asistenciasuco.application.features.coordinador.consultarperiodosacademicos.primaryports.mapper.ConsultarPeriodosAcademicosMapper;
import co.edu.uco.asistenciasuco.application.features.coordinador.consultarperiodosacademicos.usecase.mapper.ConsultarPeriodosAcademicosRepositoryMapper;
import co.edu.uco.asistenciasuco.application.features.coordinador.consultarperiodosacademicospaginados.usecase.ConsultarPeriodosAcademicosPaginadosUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.PeriodoAcademicoQueryPort;

import java.util.Locale;
import java.util.Objects;

/**
 * PAG-SERVIDOR lote 4: normaliza los criterios (el estado en mayusculas o nulo si viene vacio) y delega en la base, que valida el
 * perfil (SEC_001 -&gt; 403) y la pagina (PAG_001), filtra sin tildes y devuelve solo la pagina pedida con el total.
 */
public final class ConsultarPeriodosAcademicosPaginadosUseCaseImpl implements ConsultarPeriodosAcademicosPaginadosUseCase {

    private final PeriodoAcademicoQueryPort queryPort;

    public ConsultarPeriodosAcademicosPaginadosUseCaseImpl(final PeriodoAcademicoQueryPort queryPort) {
        this.queryPort = Objects.requireNonNull(queryPort, "PeriodoAcademicoQueryPort es obligatorio.");
    }

    @Override
    public Resultado execute(final Comando comando) {
        final CriteriosPaginaAdmin criterios = comando == null
                ? CriteriosPaginaAdmin.of(null, null, null, null)
                : CriteriosPaginaAdmin.of(comando.usuarioEjecutor(), comando.busqueda(), comando.pagina(), comando.tamano());
        final String estado = comando.estado() == null || comando.estado().isBlank() ? null : comando.estado().trim().toUpperCase(Locale.ROOT);
        final var pagina = queryPort.consultarPeriodosAcademicosPaginados(criterios.usuarioEjecutor(), criterios.busqueda(), estado,
                criterios.pagina(), criterios.tamano());
        return new Resultado(pagina.elementos().stream().map(ConsultarPeriodosAcademicosRepositoryMapper::toDomain)
                .map(ConsultarPeriodosAcademicosMapper::toDTO).toList(), criterios.pagina(), criterios.tamano(), pagina.totalRegistros());
    }
}
