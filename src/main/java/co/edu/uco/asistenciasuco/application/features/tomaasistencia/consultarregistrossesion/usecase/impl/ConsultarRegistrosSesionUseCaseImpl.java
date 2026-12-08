package co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarregistrossesion.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.asistencia.common.PaginaResultado;
import co.edu.uco.asistenciasuco.application.features.asistencia.common.ParametrosPaginacion;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.FiltrosConsultaToma;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.RegistroSesionFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.SesionTitularAcceso;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarregistrossesion.usecase.ConsultarRegistrosSesionUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.TomaAsistenciaRepositoryPort;

import java.util.Objects;

/** PAG-SERVIDOR lote 6: titularidad en Application y en el SP {@code usp_consultar_registros_sesion_paginado}. */
public final class ConsultarRegistrosSesionUseCaseImpl implements ConsultarRegistrosSesionUseCase {

    private final SesionTitularAcceso sesiones;
    private final TomaAsistenciaRepositoryPort repositorio;

    public ConsultarRegistrosSesionUseCaseImpl(final SesionTitularAcceso sesiones, final TomaAsistenciaRepositoryPort repositorio) {
        this.sesiones = Objects.requireNonNull(sesiones, "SesionTitularAcceso es obligatorio.");
        this.repositorio = Objects.requireNonNull(repositorio, "TomaAsistenciaRepositoryPort es obligatorio.");
    }

    @Override
    public PaginaResultado<RegistroSesionFila> execute(final Consulta consulta) {
        Objects.requireNonNull(consulta, "La consulta del detalle de la sesion es obligatoria.");
        final String busqueda = FiltrosConsultaToma.busqueda(consulta.busqueda());
        sesiones.exigirTitular(consulta.sesionId(), consulta.usuarioEjecutor());
        return repositorio.consultarRegistrosSesion(consulta.sesionId(), busqueda,
                ParametrosPaginacion.pagina(consulta.pagina()), ParametrosPaginacion.tamano(consulta.tamano()), consulta.usuarioEjecutor());
    }
}
