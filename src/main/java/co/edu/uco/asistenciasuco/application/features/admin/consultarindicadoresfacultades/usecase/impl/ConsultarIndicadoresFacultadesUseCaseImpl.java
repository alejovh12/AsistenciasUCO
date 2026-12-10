package co.edu.uco.asistenciasuco.application.features.admin.consultarindicadoresfacultades.usecase.impl;

import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.features.admin.consultarindicadoresfacultades.usecase.ConsultarIndicadoresFacultadesUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.FacultadQueryPort;

import java.util.Objects;

/** E2E P3 F5: delega en la base, que valida el perfil (SEC_001 -&gt; 403) y cuenta las facultades sin recorrer sus programas ni matriculas. */
public final class ConsultarIndicadoresFacultadesUseCaseImpl implements ConsultarIndicadoresFacultadesUseCase {

    private final FacultadQueryPort queryPort;

    public ConsultarIndicadoresFacultadesUseCaseImpl(final FacultadQueryPort queryPort) {
        this.queryPort = Objects.requireNonNull(queryPort, "FacultadQueryPort es obligatorio.");
    }

    @Override
    public Resultado execute(final Comando comando) {
        if (comando == null || comando.usuarioEjecutor() == null) {
            throw new ValidationException(MensajeUsuarioErrorCode.VAL_APP_008);
        }
        final var indicadores = queryPort.consultarIndicadoresFacultades(comando.usuarioEjecutor());
        return new Resultado(indicadores.total(), indicadores.activas(), indicadores.inactivas(), indicadores.conDecano());
    }
}
