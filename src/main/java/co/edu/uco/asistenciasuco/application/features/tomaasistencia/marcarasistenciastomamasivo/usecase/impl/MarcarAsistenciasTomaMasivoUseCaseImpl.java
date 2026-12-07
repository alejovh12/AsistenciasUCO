package co.edu.uco.asistenciasuco.application.features.tomaasistencia.marcarasistenciastomamasivo.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.alertainasistencia.common.EvaluadorAlertasInasistencia;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.FiltrosConsultaToma;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.TomaAsistenciaAcceso;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.TomaAsistenciaEventos;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.marcarasistenciastomamasivo.usecase.MarcarAsistenciasTomaMasivoUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.TomaAsistenciaRepositoryPort;

import java.util.Map;
import java.util.Objects;

/**
 * PAG-SERVIDOR lote 6: la accion se valida aqui (PRESENTES o FALTANTES) y en el SP, que tambien valida la titularidad y la ventana
 * y elige a los estudiantes con la toma bloqueada. Si cambio a alguien publica {@code ASISTENCIAS_TOMA_ACTUALIZADAS} y evalua las
 * alertas del grupo, como el lote de la toma.
 */
public final class MarcarAsistenciasTomaMasivoUseCaseImpl implements MarcarAsistenciasTomaMasivoUseCase {

    private final TomaAsistenciaAcceso acceso;
    private final TomaAsistenciaRepositoryPort repositorio;
    private final TomaAsistenciaEventos eventos;
    private final EvaluadorAlertasInasistencia evaluador;

    public MarcarAsistenciasTomaMasivoUseCaseImpl(
            final TomaAsistenciaAcceso acceso,
            final TomaAsistenciaRepositoryPort repositorio,
            final TomaAsistenciaEventos eventos,
            final EvaluadorAlertasInasistencia evaluador
    ) {
        this.acceso = Objects.requireNonNull(acceso, "TomaAsistenciaAcceso es obligatorio.");
        this.repositorio = Objects.requireNonNull(repositorio, "TomaAsistenciaRepositoryPort es obligatorio.");
        this.eventos = Objects.requireNonNull(eventos, "TomaAsistenciaEventos es obligatorio.");
        this.evaluador = Objects.requireNonNull(evaluador, "EvaluadorAlertasInasistencia es obligatorio.");
    }

    @Override
    public Resultado execute(final Comando comando) {
        Objects.requireNonNull(comando, "El comando de la accion masiva de la toma es obligatorio.");
        final String accion = FiltrosConsultaToma.accionMasiva(comando.accion());
        acceso.exigirTitular(comando.tomaId(), comando.usuarioEjecutor());
        final TomaAsistenciaRepositoryPort.LoteRegistrado lote = repositorio.marcarMasivo(comando.tomaId(), accion, comando.usuarioEjecutor());
        if (lote.totalRegistros() > 0) {
            eventos.publicar(TomaAsistenciaEventos.ASISTENCIAS_TOMA_ACTUALIZADAS, Map.of(
                    "grupo", lote.idGrupo().toString(),
                    "sesion", lote.idSesion().toString(),
                    "toma", lote.idToma().toString(),
                    "totalRegistros", lote.totalRegistros()));
            evaluador.evaluarYAvisar(lote.idGrupo(), null);
        }
        return new Resultado(lote.idToma(), lote.idSesion(), lote.totalRegistros());
    }
}
