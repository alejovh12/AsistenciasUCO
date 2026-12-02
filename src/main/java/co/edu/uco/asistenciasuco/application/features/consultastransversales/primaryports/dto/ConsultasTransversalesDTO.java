package co.edu.uco.asistenciasuco.application.features.consultastransversales.primaryports.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * DTO de salida de HU112 (programas y creditos), HU128 (docentes), HU143 (asignaturas), HU157 (ficha unificada),
 * HU061 (consolidado por grupo), HU172 (eventos de auditoria) y HU147 (componentes de formacion).
 */
public final class ConsultasTransversalesDTO {

    private ConsultasTransversalesDTO() {
    }

    public record PaginaDTO<T>(List<T> elementos, int total) {
    }

    public record ProgramaCreditosDTO(UUID idPrograma, String nombrePrograma, String nombreTipoPrograma,
                                      String nombreModalidad, String nombreJornada, boolean programaActivo,
                                      UUID idPlanEstudio, Integer inpPlanEstudio, boolean planActivo,
                                      int totalSemestres, int totalAsignaturas, int totalCreditos) {
    }

    /**
     * HU128/HU136: {@code tieneVinculoActivo} es falso para un docente retirado de todos sus programas.
     * CIERRE-W1B: nombres y apellidos separados (y agrupados) y tipo de documento; el frontend no parte el nombre completo.
     */
    public record DocenteFacultadDTO(UUID idDocente, String numeroIdentificacion, String nombreCompleto,
                                     String correo, boolean activo, String programas, int totalProgramas,
                                     int totalGrupos, boolean tieneVinculoActivo, String primerNombre,
                                     String segundoNombre, String primerApellido, String segundoApellido,
                                     String nombres, String apellidos, UUID idTipoIdentificacion,
                                     String codigoTipoIdentificacion) {

        public DocenteFacultadDTO(final UUID idDocente, final String numeroIdentificacion, final String nombreCompleto,
                                  final String correo, final boolean activo, final String programas,
                                  final int totalProgramas, final int totalGrupos, final boolean tieneVinculoActivo) {
            this(idDocente, numeroIdentificacion, nombreCompleto, correo, activo, programas, totalProgramas, totalGrupos,
                    tieneVinculoActivo, null, null, null, null, null, null, null, null);
        }

        public DocenteFacultadDTO(final UUID idDocente, final String numeroIdentificacion, final String nombreCompleto,
                                  final String correo, final boolean activo, final String programas,
                                  final int totalProgramas, final int totalGrupos) {
            this(idDocente, numeroIdentificacion, nombreCompleto, correo, activo, programas, totalProgramas, totalGrupos, true);
        }
    }

    public record AsignaturaInstitucionDTO(UUID idAsignatura, String codigo, String nombre, Integer creditos,
                                           String nombreArea, String nombreComponente, String planes, Integer totalPlanes,
                                           boolean activa) {
    }

    /** CIERRE-W1B: nombres y apellidos separados (y agrupados) tal como los guarda la BD. */
    public record EstudianteInstitucionDTO(UUID idEstudiante, String numeroIdentificacion, String nombreCompleto,
                                           String correo, boolean activo, String facultades, String programas,
                                           int totalGrupos, String primerNombre, String segundoNombre,
                                           String primerApellido, String segundoApellido, String nombres,
                                           String apellidos, String tipoIdentificacion, Boolean correoConfirmado) {

        /** Forma previa a E2E H-30: sin el estado del correo ({@code correoConfirmado} nulo = no informado por la BD). */
        public EstudianteInstitucionDTO(final UUID idEstudiante, final String numeroIdentificacion,
                                        final String nombreCompleto, final String correo, final boolean activo,
                                        final String facultades, final String programas, final int totalGrupos,
                                        final String primerNombre, final String segundoNombre,
                                        final String primerApellido, final String segundoApellido, final String nombres,
                                        final String apellidos, final String tipoIdentificacion) {
            this(idEstudiante, numeroIdentificacion, nombreCompleto, correo, activo, facultades, programas, totalGrupos,
                    primerNombre, segundoNombre, primerApellido, segundoApellido, nombres, apellidos, tipoIdentificacion, null);
        }

        public EstudianteInstitucionDTO(final UUID idEstudiante, final String numeroIdentificacion,
                                        final String nombreCompleto, final String correo, final boolean activo,
                                        final String facultades, final String programas, final int totalGrupos) {
            this(idEstudiante, numeroIdentificacion, nombreCompleto, correo, activo, facultades, programas, totalGrupos,
                    null, null, null, null, null, null, null, null);
        }
    }

    /** Una matricula del historial; los campos del grupo y del resumen son nulos si el programa no tiene grupos. */
    public record MatriculaHistorialDTO(UUID idFacultad, String nombreFacultad, UUID idPrograma,
                                        String nombrePrograma, Integer inpPlanEstudio, UUID idPeriodoAcademico,
                                        String codigoPeriodo, String nombrePeriodo, UUID idGrupo, Integer codigoGrupo,
                                        UUID idAsignatura, String nombreAsignatura, String codigoEstadoEstudiante,
                                        String nombreEstadoEstudiante, ResumenAsistenciaDTO resumen) {
    }

    public record ResumenAsistenciaDTO(int sesionesEjecutadas, int asistencias, int faltasSinJustaCausa,
                                       int excusas, BigDecimal porcentajeInasistencia, String codigoPermanencia,
                                       int tomasDictadas, BigDecimal horasDictadas, BigDecimal horasFalta) {
    }

    public record FichaUnificadaDTO(UUID idEstudiante, String tipoIdentificacion, String numeroIdentificacion,
                                    String nombreCompleto, String correo, boolean activo,
                                    List<MatriculaHistorialDTO> matriculas) {
    }

    /** Una fila por grupo; los porcentajes se calculan sobre sesiones ejecutadas x estudiantes activos. */
    public record ConsolidadoGrupoDTO(UUID idGrupo, Integer codigoGrupo, String nombreGrupo, UUID idPeriodoAcademico,
                                      String nombrePeriodoAcademico, UUID idPrograma, String nombrePrograma,
                                      UUID idAsignatura, String nombreAsignatura, UUID idDocente,
                                      String nombreDocente, int estudiantesActivos, int sesionesEjecutadas,
                                      int asistencias, int faltasSinJustaCausa, int excusas,
                                      BigDecimal porcentajeAsistencia, BigDecimal porcentajeInasistencia,
                                      int estudiantesRiesgo, int estudiantesPerdida, BigDecimal horasDictadas,
                                      BigDecimal porcentajeExcusa, BigDecimal porcentajeSinRegistro, String codigoPermanencia,
                                      BigDecimal porcentajePorDictar) {
        /** Forma previa a la revision final P3 (BD-8): sin porcentajePorDictar (nulo). */
        public ConsolidadoGrupoDTO(UUID idGrupo, Integer codigoGrupo, String nombreGrupo, UUID idPeriodoAcademico, String nombrePeriodoAcademico, UUID idPrograma, String nombrePrograma, UUID idAsignatura, String nombreAsignatura, UUID idDocente, String nombreDocente, int estudiantesActivos, int sesionesEjecutadas, int asistencias, int faltasSinJustaCausa, int excusas, BigDecimal porcentajeAsistencia, BigDecimal porcentajeInasistencia, int estudiantesRiesgo, int estudiantesPerdida, BigDecimal horasDictadas, BigDecimal porcentajeExcusa, BigDecimal porcentajeSinRegistro, String codigoPermanencia) {
            this(idGrupo, codigoGrupo, nombreGrupo, idPeriodoAcademico, nombrePeriodoAcademico, idPrograma, nombrePrograma, idAsignatura, nombreAsignatura, idDocente, nombreDocente, estudiantesActivos, sesionesEjecutadas, asistencias, faltasSinJustaCausa, excusas, porcentajeAsistencia, porcentajeInasistencia, estudiantesRiesgo, estudiantesPerdida, horasDictadas, porcentajeExcusa, porcentajeSinRegistro, codigoPermanencia, null);
        }
    }

    public record EventoAuditoriaDTO(UUID id, OffsetDateTime ocurridoEn, String idActor, String tipoActor,
                                     String nombreActor, String accion, String tipoRecurso, String idRecurso,
                                     String resultado, UUID idTraza, String metodoHttp, String ruta,
                                     Integer estadoHttp, String ipCliente, String codigoError, String metadatos,
                                     boolean accionAsistencia) {
    }

    /** Filtros opcionales de HU061. */
    public record FiltroConsolidadoDTO(UUID idPeriodoAcademico, UUID idPrograma, UUID idAsignatura, UUID idDocente) {
    }

    /**
     * Filtros de HU172; {@code soloAsistencia} nulo equivale a true (solo acciones de asistencia), salvo con
     * {@code soloAdministracion} (CULM-001 D.6: solo rutas administrativas, excluyente con {@code soloAsistencia = true}).
     */
    public record FiltroAuditoriaDTO(OffsetDateTime desde, OffsetDateTime hasta, String accion, String tipoRecurso,
                                     String idRecurso, UUID idUsuarioActor, String resultado,
                                     Boolean soloAsistencia, UUID idTraza, Boolean soloAdministracion) {
    }

    /** HU155: estado de un catalogo de negocio; {@code catalogo} es SOLICITUD o ESTUDIANTE_GRUPO. */
    public record EstadoSistemaDTO(String catalogo, UUID id, String codigo, String nombre) {
    }

    /** HU005/HU016: categoria de justificacion; el formulario de reclamo envia {@code nombre} como categoria. */
    public record CategoriaJustificacionDTO(UUID id, String codigo, String nombre, String descripcion, boolean requiereSoporte) {
    }

    /** CIERRE-W2A: una opcion (id y nombre) de los filtros de materia y docente del consolidado. */
    public record OpcionFiltroDTO(UUID id, String nombre) {
    }

    /** CIERRE-W2A: opciones de los filtros del consolidado, completas y dentro del ambito del usuario. */
    public record OpcionesConsolidadoDTO(List<OpcionFiltroDTO> asignaturas, List<OpcionFiltroDTO> docentes) {
    }

    public record ComponenteFormacionDTO(UUID idComponente, String codigo, String nombre, int totalAsignaturas) {
    }
}
