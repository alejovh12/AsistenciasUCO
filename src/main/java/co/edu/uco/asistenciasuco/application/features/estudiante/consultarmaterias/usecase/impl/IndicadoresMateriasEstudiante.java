package co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.asistencia.common.dto.IndicadoresAsistenciaDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.usecase.domain.MateriaEstudianteDomain;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.HorasProgramadasEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.HorasProgramadasEstudianteProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.ResumenAsistenciaQueryPort;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Indicadores de asistencia y carga horaria de las materias del estudiante, compartidos por la lista completa y por la pagina
 * (PAG-SERVIDOR lote 1). CULM-001 B.2 (F-EST-002, contrato 3.2.8): une por {@code idGrupo} las materias con
 * {@code usp_consultar_resumen_asistencia_estudiante} (una llamada); una materia sin fila de resumen recibe indicadores en cero
 * (nunca nulos) con los umbrales conocidos. HU019: une tambien por {@code idGrupo} las horas programadas del grupo
 * ({@code usp_consultar_horas_programadas_estudiante}, una llamada); sin fila, la carga horaria queda en nulo.
 */
public final class IndicadoresMateriasEstudiante {

    private final ResumenAsistenciaQueryPort resumenPort;
    private final HorasProgramadasEstudianteQueryPort horasProgramadasPort;

    public IndicadoresMateriasEstudiante(final ResumenAsistenciaQueryPort resumenPort,
                                         final HorasProgramadasEstudianteQueryPort horasProgramadasPort) {
        this.resumenPort = Objects.requireNonNull(resumenPort);
        this.horasProgramadasPort = Objects.requireNonNull(horasProgramadasPort);
    }

    /** Materias con sus indicadores y su carga horaria; sin materias no consulta nada. */
    public List<MateriaEstudianteDomain> completar(final UUID actorUsuarioId, final List<MateriaEstudianteDomain> materias) {
        if (materias.isEmpty()) {
            return materias;
        }
        final Map<UUID, IndicadoresAsistenciaDTO> porGrupo = new HashMap<>();
        IndicadoresAsistenciaDTO referencia = null;
        for (final ResumenAsistenciaQueryPort.FilaResumen fila : resumenPort.consultarResumenEstudiante(actorUsuarioId)) {
            porGrupo.put(fila.idGrupo(), fila.indicadores());
            referencia = fila.indicadores();
        }
        final IndicadoresAsistenciaDTO vacio = referencia == null
                ? IndicadoresAsistenciaDTO.sinSesiones(null, null)
                : IndicadoresAsistenciaDTO.sinSesiones(referencia.umbralAdvertencia(), referencia.umbralPerdida());
        final Map<UUID, HorasProgramadasEstudianteProjection> programadas = new HashMap<>();
        for (final HorasProgramadasEstudianteProjection fila : horasProgramadasPort.consultarHorasProgramadas(actorUsuarioId)) {
            programadas.put(fila.idGrupo(), fila);
        }
        return materias.stream()
                .map(materia -> conIndicadoresYCarga(materia, porGrupo.getOrDefault(materia.idGrupo(), vacio),
                        programadas.get(materia.idGrupo())))
                .toList();
    }

    private static MateriaEstudianteDomain conIndicadoresYCarga(final MateriaEstudianteDomain materia,
                                                                final IndicadoresAsistenciaDTO indicadores,
                                                                final HorasProgramadasEstudianteProjection carga) {
        return new MateriaEstudianteDomain(materia.idAsignatura(), materia.nombreAsignatura(), materia.idGrupo(),
                materia.nombreGrupo(), indicadores, materia.creditos(),
                carga == null ? null : carga.horasProgramadas(),
                carga == null ? null : carga.sesionesProgramadas(),
                materia.codigoEstadoMatricula(), materia.nombreEstadoMatricula(), materia.esMatriculaActiva(),
                materia.codigoAsignatura(), materia.nombreDocente());
    }
}
