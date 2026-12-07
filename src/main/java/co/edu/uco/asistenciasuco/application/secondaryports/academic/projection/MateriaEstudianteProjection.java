package co.edu.uco.asistenciasuco.application.secondaryports.academic.projection;

import java.util.UUID;

public record MateriaEstudianteProjection(
        UUID idAsignatura,
        String nombreAsignatura,
        UUID idGrupo,
        String nombreGrupo,
        Integer creditos,
        String codigoEstadoMatricula,
        String nombreEstadoMatricula,
        boolean esMatriculaActiva,
        /** PAG-SERVIDOR lote 1: codigo de la asignatura y docente del grupo (solo la consulta paginada los trae; nulos en las demas). */
        String codigoAsignatura,
        String nombreDocente
) {

    /** Sin codigo de la asignatura ni docente (consulta no paginada). */
    public MateriaEstudianteProjection(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo, final String nombreGrupo,
                                       final Integer creditos, final String codigoEstadoMatricula, final String nombreEstadoMatricula,
                                       final boolean esMatriculaActiva) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, creditos, codigoEstadoMatricula, nombreEstadoMatricula, esMatriculaActiva,
                null, null);
    }

    /** Forma previa a E2E H-18: sin estado de matricula (la consulta solo traia matriculas activas). */
    public MateriaEstudianteProjection(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo, final String nombreGrupo, final Integer creditos) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, creditos, null, null, true);
    }


    /** Sin creditos (consultas que no los traen). */
    public MateriaEstudianteProjection(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo, final String nombreGrupo) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, null);
    }
}
