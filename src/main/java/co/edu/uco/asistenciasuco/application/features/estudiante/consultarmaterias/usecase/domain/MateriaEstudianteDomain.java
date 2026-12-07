package co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.usecase.domain;

import co.edu.uco.asistenciasuco.application.features.asistencia.common.dto.IndicadoresAsistenciaDTO;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Modelo de resultado interno de la consulta de materias del estudiante. CULM-001 B.2 (F-EST-002): incluye los
 * indicadores de asistencia por horas de la matricula. HU019: {@code horasProgramadas} y {@code sesionesProgramadas} son
 * la carga horaria total del grupo (sesiones no canceladas, dictadas o por dictar); nulos si no se conocen.
 */
public record MateriaEstudianteDomain(UUID idAsignatura, String nombreAsignatura, UUID idGrupo, String nombreGrupo,
                                      IndicadoresAsistenciaDTO indicadores, Integer creditos,
                                      BigDecimal horasProgramadas, Integer sesionesProgramadas,
                                      String codigoEstadoMatricula, String nombreEstadoMatricula, boolean esMatriculaActiva,
                                      String codigoAsignatura, String nombreDocente) {

    /** Sin codigo de la asignatura ni docente (PAG-SERVIDOR lote 1: solo la consulta paginada los trae). */
    public MateriaEstudianteDomain(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo, final String nombreGrupo,
                                      final IndicadoresAsistenciaDTO indicadores, final Integer creditos, final BigDecimal horasProgramadas,
                                      final Integer sesionesProgramadas, final String codigoEstadoMatricula, final String nombreEstadoMatricula,
                                      final boolean esMatriculaActiva) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, indicadores, creditos, horasProgramadas, sesionesProgramadas,
                codigoEstadoMatricula, nombreEstadoMatricula, esMatriculaActiva, null, null);
    }

    /** Forma previa a E2E H-18: sin estado de matricula (activa por defecto). */
    public MateriaEstudianteDomain(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo,
                                   final String nombreGrupo, final IndicadoresAsistenciaDTO indicadores, final Integer creditos,
                                   final BigDecimal horasProgramadas, final Integer sesionesProgramadas) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, indicadores, creditos, horasProgramadas, sesionesProgramadas, null, null, true);
    }

    /** Sin carga horaria programada (consultas que no la traen). */
    public MateriaEstudianteDomain(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo,
                                   final String nombreGrupo, final IndicadoresAsistenciaDTO indicadores, final Integer creditos) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, indicadores, creditos, null, null);
    }

    public MateriaEstudianteDomain(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo,
                                   final String nombreGrupo, final IndicadoresAsistenciaDTO indicadores) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, indicadores, null);
    }

    public MateriaEstudianteDomain(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo,
                                   final String nombreGrupo) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, IndicadoresAsistenciaDTO.sinSesiones(null, null));
    }
}
