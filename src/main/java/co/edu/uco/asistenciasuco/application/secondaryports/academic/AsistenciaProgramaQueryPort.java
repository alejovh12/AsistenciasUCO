package co.edu.uco.asistenciasuco.application.secondaryports.academic;

import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.FranjaHorarioRepositoryProjection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * HU064/HU060/HU061: consultas de solo lectura del coordinador sobre su programa. El provider DB filtra por el
 * usuario ejecutor (vistas {@code uv_auth_*}): un coordinador nunca ve grupos, sesiones ni asistencias de otro
 * programa.
 */
public interface AsistenciaProgramaQueryPort {

    /** Sin filtro por caracter de la asignatura. */
    default Pagina<GrupoProgramaProjection> consultarGrupos(UUID idUsuarioEjecutor, UUID idPeriodoAcademico, String busqueda,
                                                            int pagina, int tamano) {
        return consultarGrupos(idUsuarioEjecutor, idPeriodoAcademico, busqueda, null, pagina, tamano);
    }

    /**
     * E2E H-32/H-33: {@code codigoCaracter} (OBL, OPT, ...) filtra en la base por el caracter de la asignatura en los planes de
     * los programas que coordina el ejecutor; nulo = sin filtro.
     */
    Pagina<GrupoProgramaProjection> consultarGrupos(UUID idUsuarioEjecutor, UUID idPeriodoAcademico, String busqueda,
                                                     String codigoCaracter, int pagina, int tamano);

    Pagina<SesionGrupoProjection> consultarSesionesGrupo(UUID idUsuarioEjecutor, UUID idGrupo, LocalDate desde,
                                                          LocalDate hasta, int pagina, int tamano);

    Pagina<AsistenciaSesionProjection> consultarAsistenciasSesion(UUID idUsuarioEjecutor, UUID idSesion, Boolean asistio,
                                                                   int pagina, int tamano);

    record Pagina<T>(List<T> elementos, int total) {
    }

    record GrupoProgramaProjection(UUID id, Integer codigo, String nombre, UUID idAsignatura, String nombreAsignatura,
                                   UUID idDocente, Integer capacidadMaxima, Integer estudiantesActivos,
                                   Integer cuposDisponibles, boolean habilitado, LocalDate inicioPeriodo,
                                   LocalDate finPeriodo, List<FranjaHorarioRepositoryProjection> franjas,
                                   UUID idProgramaResponsable, String nombreProgramaResponsable, boolean esResponsable,
                                   String nombreDocente, UUID idPeriodoAcademico, String nombrePeriodoAcademico) {

        /** Forma previa a E2E H-32 (migracion 92): sin el periodo del grupo (nulo). */
        public GrupoProgramaProjection(UUID id, Integer codigo, String nombre, UUID idAsignatura, String nombreAsignatura,
                                       UUID idDocente, Integer capacidadMaxima, Integer estudiantesActivos,
                                       Integer cuposDisponibles, boolean habilitado, LocalDate inicioPeriodo,
                                       LocalDate finPeriodo, List<FranjaHorarioRepositoryProjection> franjas,
                                       UUID idProgramaResponsable, String nombreProgramaResponsable, boolean esResponsable,
                                       String nombreDocente) {
            this(id, codigo, nombre, idAsignatura, nombreAsignatura, idDocente, capacidadMaxima, estudiantesActivos,
                    cuposDisponibles, habilitado, inicioPeriodo, finPeriodo, franjas, idProgramaResponsable,
                    nombreProgramaResponsable, esResponsable, nombreDocente, null, null);
        }

        /** Forma previa a la revision final P3 (BD-9): sin nombreDocente (nulo). */
        public GrupoProgramaProjection(UUID id, Integer codigo, String nombre, UUID idAsignatura, String nombreAsignatura,
                                       UUID idDocente, Integer capacidadMaxima, Integer estudiantesActivos,
                                       Integer cuposDisponibles, boolean habilitado, LocalDate inicioPeriodo,
                                       LocalDate finPeriodo, List<FranjaHorarioRepositoryProjection> franjas,
                                       UUID idProgramaResponsable, String nombreProgramaResponsable, boolean esResponsable) {
            this(id, codigo, nombre, idAsignatura, nombreAsignatura, idDocente, capacidadMaxima, estudiantesActivos,
                    cuposDisponibles, habilitado, inicioPeriodo, finPeriodo, franjas, idProgramaResponsable,
                    nombreProgramaResponsable, esResponsable, null);
        }

        /** Sin programa responsable (DEC-077): para pruebas y consumidores que no lo necesitan. */
        public GrupoProgramaProjection(UUID id, Integer codigo, String nombre, UUID idAsignatura, String nombreAsignatura,
                                       UUID idDocente, Integer capacidadMaxima, Integer estudiantesActivos,
                                       Integer cuposDisponibles, boolean habilitado, LocalDate inicioPeriodo,
                                       LocalDate finPeriodo, List<FranjaHorarioRepositoryProjection> franjas) {
            this(id, codigo, nombre, idAsignatura, nombreAsignatura, idDocente, capacidadMaxima, estudiantesActivos,
                    cuposDisponibles, habilitado, inicioPeriodo, finPeriodo, franjas, null, null, false, null);
        }

        /** Sin horario: solo para pruebas y consumidores que no lo necesitan. */
        public GrupoProgramaProjection(UUID id, Integer codigo, String nombre, UUID idAsignatura, String nombreAsignatura,
                                       UUID idDocente, Integer capacidadMaxima, Integer estudiantesActivos,
                                       Integer cuposDisponibles, boolean habilitado, LocalDate inicioPeriodo,
                                       LocalDate finPeriodo) {
            this(id, codigo, nombre, idAsignatura, nombreAsignatura, idDocente, capacidadMaxima, estudiantesActivos,
                    cuposDisponibles, habilitado, inicioPeriodo, finPeriodo, List.of());
        }

        public GrupoProgramaProjection {
            franjas = franjas == null ? List.of() : List.copyOf(franjas);
        }
    }

    record SesionGrupoProjection(UUID id, UUID idGrupo, Integer codigoGrupo, String nombreGrupo, String nombre,
                                 Integer numero, String codigo, Integer numeroSemana, LocalDateTime fechaHoraInicio,
                                 LocalDateTime fechaHoraFin) {
    }

    record AsistenciaSesionProjection(UUID idDetalleAsistencia, UUID idSesion, String nombreSesion, UUID idEstudiante,
                                      String numeroIdentificacion, String nombreCompleto, boolean asistio,
                                      String codigoRazonCausa, String nombreRazonCausa, LocalDateTime fechaHoraInicio,
                                      LocalDateTime fechaHoraFin) {
    }
}
