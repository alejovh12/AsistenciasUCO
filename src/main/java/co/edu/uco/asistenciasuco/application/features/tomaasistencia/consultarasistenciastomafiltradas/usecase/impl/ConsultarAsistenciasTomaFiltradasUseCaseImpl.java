package co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarasistenciastomafiltradas.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.asistencia.common.ParametrosPaginacion;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.AsistenciasTomaFiltradas;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.FiltrosConsultaToma;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.TomaAsistenciaAcceso;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarasistenciastomafiltradas.usecase.ConsultarAsistenciasTomaFiltradasUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.TomaAsistenciaRepositoryPort;

import java.util.Objects;

/** PAG-SERVIDOR lote 6: titularidad en Application y en el SP; el filtro y la busqueda se normalizan aqui y los repite el SP. */
public final class ConsultarAsistenciasTomaFiltradasUseCaseImpl implements ConsultarAsistenciasTomaFiltradasUseCase {

    private final TomaAsistenciaAcceso acceso;
    private final TomaAsistenciaRepositoryPort repositorio;

    public ConsultarAsistenciasTomaFiltradasUseCaseImpl(final TomaAsistenciaAcceso acceso, final TomaAsistenciaRepositoryPort repositorio) {
        this.acceso = Objects.requireNonNull(acceso, "TomaAsistenciaAcceso es obligatorio.");
        this.repositorio = Objects.requireNonNull(repositorio, "TomaAsistenciaRepositoryPort es obligatorio.");
    }

    @Override
    public AsistenciasTomaFiltradas execute(final Consulta consulta) {
        Objects.requireNonNull(consulta, "La consulta de la toma es obligatoria.");
        final String estado = FiltrosConsultaToma.estado(consulta.estado());
        final String busqueda = FiltrosConsultaToma.busqueda(consulta.busqueda());
        acceso.exigirTitular(consulta.tomaId(), consulta.usuarioEjecutor());
        return repositorio.consultarAsistenciasFiltradas(consulta.tomaId(), estado, busqueda, ParametrosPaginacion.pagina(consulta.pagina()),
                ParametrosPaginacion.tamano(consulta.tamano()), consulta.usuarioEjecutor());
    }
}
