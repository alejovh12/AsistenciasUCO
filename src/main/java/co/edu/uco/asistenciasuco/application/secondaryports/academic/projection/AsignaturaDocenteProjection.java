package co.edu.uco.asistenciasuco.application.secondaryports.academic.projection;

import java.util.UUID;

public record AsignaturaDocenteProjection(
        UUID idAsignatura,
        String nombreAsignatura,
        UUID idGrupo,
        String nombreGrupo,
        UUID idPrograma,
        String nombrePrograma,
        UUID idTipoPrograma,
        String nombreTipoPrograma,
        Integer estudiantesActivos,
        /** Cupo máximo del grupo (uv_grupo); nulo si no se conoce. */
        Integer capacidadMaximaPermitida,
        /** E2E H-56: nombre completo del docente titular del grupo (uv_docente.nombreCompleto); nulo si no se conoce. */
        String nombreDocente,
        /** E2E H-32: periodo academico del grupo (uv_grupo / uv_periodo_academico); nulo si no se conoce. */
        UUID idPeriodoAcademico,
        String nombrePeriodoAcademico,
        /** PAG-SERVIDOR lote 1: codigo de la asignatura (solo la consulta paginada lo trae; nulo en las demas). */
        String codigoAsignatura
) {
    /** Compatibilidad: sin codigo de la asignatura. */
    public AsignaturaDocenteProjection(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo, final String nombreGrupo, final UUID idPrograma, final String nombrePrograma, final UUID idTipoPrograma, final String nombreTipoPrograma, final Integer estudiantesActivos, final Integer capacidadMaximaPermitida, final String nombreDocente, final UUID idPeriodoAcademico, final String nombrePeriodoAcademico) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, idPrograma, nombrePrograma, idTipoPrograma, nombreTipoPrograma, estudiantesActivos, capacidadMaximaPermitida, nombreDocente, idPeriodoAcademico, nombrePeriodoAcademico, null);
    }

    /** Compatibilidad: sin periodo academico del grupo. */
    public AsignaturaDocenteProjection(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo, final String nombreGrupo, final UUID idPrograma, final String nombrePrograma, final UUID idTipoPrograma, final String nombreTipoPrograma, final Integer estudiantesActivos, final Integer capacidadMaximaPermitida, final String nombreDocente) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, idPrograma, nombrePrograma, idTipoPrograma, nombreTipoPrograma, estudiantesActivos, capacidadMaximaPermitida, nombreDocente, null, null);
    }

    /** Compatibilidad: sin nombre del docente titular. */
    public AsignaturaDocenteProjection(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo, final String nombreGrupo, final UUID idPrograma, final String nombrePrograma, final UUID idTipoPrograma, final String nombreTipoPrograma, final Integer estudiantesActivos, final Integer capacidadMaximaPermitida) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, idPrograma, nombrePrograma, idTipoPrograma, nombreTipoPrograma, estudiantesActivos, capacidadMaximaPermitida, null);
    }

    /** Compatibilidad: sin capacidad informada. */
    public AsignaturaDocenteProjection(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo, final String nombreGrupo, final UUID idPrograma, final String nombrePrograma, final UUID idTipoPrograma, final String nombreTipoPrograma, final Integer estudiantesActivos) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, idPrograma, nombrePrograma, idTipoPrograma, nombreTipoPrograma, estudiantesActivos, null, null);
    }
}
