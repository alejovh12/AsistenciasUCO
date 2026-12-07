package co.edu.uco.asistenciasuco.application.features.admin.consultarfacultadespaginadas.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.admin.common.CriteriosPaginaAdmin;
import co.edu.uco.asistenciasuco.application.features.admin.consultarfacultades.primaryports.mapper.ConsultarFacultadesMapper;
import co.edu.uco.asistenciasuco.application.features.admin.consultarfacultades.usecase.mapper.ConsultarFacultadesRepositoryMapper;
import co.edu.uco.asistenciasuco.application.features.admin.consultarfacultadespaginadas.usecase.ConsultarFacultadesPaginadasUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.FacultadQueryPort;

import java.util.Objects;

/**
 * PAG-SERVIDOR lote 3: normaliza los criterios y delega en la base, que valida el perfil (SEC_001 -&gt; 403) y la pagina (PAG_001),
 * filtra sin tildes y devuelve solo la pagina pedida con el total.
 */
public final class ConsultarFacultadesPaginadasUseCaseImpl implements ConsultarFacultadesPaginadasUseCase {

    private final FacultadQueryPort queryPort;

    public ConsultarFacultadesPaginadasUseCaseImpl(final FacultadQueryPort queryPort) {
        this.queryPort = Objects.requireNonNull(queryPort, "FacultadQueryPort es obligatorio.");
    }

    @Override
    public Resultado execute(final Comando comando) {
        final CriteriosPaginaAdmin criterios = comando == null
                ? CriteriosPaginaAdmin.of(null, null, null, null)
                : CriteriosPaginaAdmin.of(comando.usuarioEjecutor(), comando.busqueda(), comando.pagina(), comando.tamano());
        final var pagina = queryPort.consultarFacultadesPaginadas(criterios.usuarioEjecutor(), criterios.busqueda(), comando.estaActiva(),
                criterios.pagina(), criterios.tamano());
        return new Resultado(pagina.elementos().stream().map(ConsultarFacultadesRepositoryMapper::toDomain).map(ConsultarFacultadesMapper::toDTO).toList(),
                criterios.pagina(), criterios.tamano(), pagina.totalRegistros());
    }
}
