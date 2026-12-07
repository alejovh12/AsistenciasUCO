package co.edu.uco.asistenciasuco.application.features.docente.consultarasignaturas.usecase.domain;

import java.util.UUID;

/**
 * Modelo de resultado interno de la consulta de asignaturas del docente.
 */
public record AsignaturaDocenteDomain(UUID idAsignatura, String nombreAsignatura, UUID idGrupo,
                                      String nombreGrupo, UUID idPrograma, String nombrePrograma,
                                      UUID idTipoPrograma, String nombreTipoPrograma, Integer estudiantesActivos,
                                      Integer capacidadMaximaPermitida, String nombreDocente,
                                      UUID idPeriodoAcademico, String nombrePeriodoAcademico,
                                      /** PAG-SERVIDOR lote 1: codigo de la asignatura (solo la consulta paginada lo trae; nulo en las demas). */
                                      String codigoAsignatura) {
    /** Compatibilidad: sin codigo de la asignatura. */
    public AsignaturaDocenteDomain(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo, final String nombreGrupo, final UUID idPrograma, final String nombrePrograma, final UUID idTipoPrograma, final String nombreTipoPrograma, final Integer estudiantesActivos, final Integer capacidadMaximaPermitida, final String nombreDocente, final UUID idPeriodoAcademico, final String nombrePeriodoAcademico) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, idPrograma, nombrePrograma, idTipoPrograma, nombreTipoPrograma, estudiantesActivos, capacidadMaximaPermitida, nombreDocente, idPeriodoAcademico, nombrePeriodoAcademico, null);
    }

    /** Compatibilidad: sin periodo academico del grupo. */
    public AsignaturaDocenteDomain(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo, final String nombreGrupo, final UUID idPrograma, final String nombrePrograma, final UUID idTipoPrograma, final String nombreTipoPrograma, final Integer estudiantesActivos, final Integer capacidadMaximaPermitida, final String nombreDocente) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, idPrograma, nombrePrograma, idTipoPrograma, nombreTipoPrograma, estudiantesActivos, capacidadMaximaPermitida, nombreDocente, null, null);
    }

    /** Compatibilidad: sin nombre del docente titular. */
    public AsignaturaDocenteDomain(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo, final String nombreGrupo, final UUID idPrograma, final String nombrePrograma, final UUID idTipoPrograma, final String nombreTipoPrograma, final Integer estudiantesActivos, final Integer capacidadMaximaPermitida) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, idPrograma, nombrePrograma, idTipoPrograma, nombreTipoPrograma, estudiantesActivos, capacidadMaximaPermitida, null);
    }

    /** Compatibilidad: sin capacidad informada. */
    public AsignaturaDocenteDomain(final UUID idAsignatura, final String nombreAsignatura, final UUID idGrupo, final String nombreGrupo, final UUID idPrograma, final String nombrePrograma, final UUID idTipoPrograma, final String nombreTipoPrograma, final Integer estudiantesActivos) {
        this(idAsignatura, nombreAsignatura, idGrupo, nombreGrupo, idPrograma, nombrePrograma, idTipoPrograma, nombreTipoPrograma, estudiantesActivos, null, null);
    }
}
