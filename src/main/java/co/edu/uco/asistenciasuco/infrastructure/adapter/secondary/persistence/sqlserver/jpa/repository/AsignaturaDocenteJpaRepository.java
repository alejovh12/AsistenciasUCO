package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.AsignaturaDocenteQueryPort;
import org.springframework.stereotype.Repository;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.AsignaturaDocenteProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaAsignaturasDocenteProjection;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.NativeRowValues;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.mapper.AcademicViewJpaProjectionMapper;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.UvDocenteEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.UvProgramaEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.JpaQueryExecutor;
import jakarta.persistence.EntityManager;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Consulta JPA-only de la asignacion academica del docente sobre {@code uv_docente} (LB-008 JPA-05). HU058: agrega el
 * tipo de programa (nivel formativo) de cada grupo desde {@code uv_programa}, sin cambiar la vista del docente.
 */
@Repository
public class AsignaturaDocenteJpaRepository implements AsignaturaDocenteQueryPort {

    static final String HQL_POR_DOCENTE = """
            select distinct d
            from UvDocenteEntity d
            where d.id = :idDocente
            order by d.nombreAsignatura, d.nombreGrupo, d.nombrePrograma
            """;

    /** HU058: tipo de programa (nivel formativo) de los programas de los grupos del docente. */
    static final String HQL_PROGRAMAS = """
            select p
            from UvProgramaEntity p
            where p.id in :ids
            """;

    /**
     * APP-04: conteo real de matriculas activas, independiente del horario del docente. E2E H-32: y el periodo academico del grupo
     * (id y nombre), porque dos grupos con el mismo nombre de periodos distintos no se distinguen sin el.
     */
    static final String HQL_ESTUDIANTES_ACTIVOS = """
            select g.id, g.estudiantesActivos, g.capacidadMaximaPermitida, g.idPeriodoAcademico, p.nombre
            from UvGrupoEntity g
            left join UvPeriodoAcademicoEntity p on p.id = g.idPeriodoAcademico
            where g.id in :idsGrupo
            """;

    private final EntityManager entityManager;

    public AsignaturaDocenteJpaRepository(final EntityManager entityManager) {
        this.entityManager = Objects.requireNonNull(entityManager, "El EntityManager de asignaturas de docente es obligatorio.");
    }

    @Override
    public List<AsignaturaDocenteProjection> consultarAsignaturasDocente(final UUID idDocente) {
        return JpaQueryExecutor.execute(
                "consultarAsignaturasDocente",
                "No fue posible consultar las asignaturas del docente desde base de datos.",
                () -> {
                    final List<UvDocenteEntity> filas = entityManager.createQuery(HQL_POR_DOCENTE, UvDocenteEntity.class)
                            .setParameter("idDocente", idDocente)
                            .getResultList();
                    final Map<UUID, UvProgramaEntity> programas = programas(filas);
                    final Map<UUID, Object[]> grupos = datosGrupo(filas);
                    // E2E H-32: uv_docente repite el grupo una vez por cada programa que lo tiene (grano docente-grupo-programa); el docente
                    // ve un grupo una sola vez (el de su primer programa por nombre) y no tantas filas como programas.
                    final Set<UUID> vistos = new HashSet<>();
                    return filas.stream()
                            .filter(fila -> fila.idGrupo() == null || vistos.add(fila.idGrupo()))
                            .map(fila -> AcademicViewJpaProjectionMapper.toAsignaturaDocente(fila,
                                    fila.idPrograma() == null ? null : programas.get(fila.idPrograma()),
                                    (Integer) dato(grupos, fila.idGrupo(), 0), (Integer) dato(grupos, fila.idGrupo(), 1),
                                    (UUID) dato(grupos, fila.idGrupo(), 2), (String) dato(grupos, fila.idGrupo(), 3)))
                            .toList();
                }
        );
    }

    private Map<UUID, UvProgramaEntity> programas(final List<UvDocenteEntity> filas) {
        final Set<UUID> ids = filas.stream().map(UvDocenteEntity::idPrograma).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return entityManager.createQuery(HQL_PROGRAMAS, UvProgramaEntity.class)
                .setParameter("ids", ids)
                .getResultList().stream()
                .collect(Collectors.toMap(UvProgramaEntity::id, Function.identity(), (a, b) -> a));
    }

    private static Object dato(final Map<UUID, Object[]> grupos, final UUID idGrupo, final int indice) {
        final Object[] datos = idGrupo == null ? null : grupos.get(idGrupo);
        return datos == null ? null : datos[indice];
    }

    /** Por grupo: {estudiantesActivos, capacidadMaximaPermitida, idPeriodoAcademico, nombrePeriodoAcademico}. */
    private Map<UUID, Object[]> datosGrupo(final List<UvDocenteEntity> filas) {
        final List<UUID> idsGrupo = filas.stream().map(UvDocenteEntity::idGrupo).filter(Objects::nonNull).distinct().toList();
        if (idsGrupo.isEmpty()) {
            return Map.of();
        }
        final Map<UUID, Object[]> datos = new HashMap<>();
        for (final Object[] fila : entityManager.createQuery(HQL_ESTUDIANTES_ACTIVOS, Object[].class)
                .setParameter("idsGrupo", idsGrupo)
                .getResultList()) {
            datos.put((UUID) fila[0], new Object[] {fila[1], fila[2], fila[3], fila[4]});
        }
        return datos;
    }

    /** PAG-SERVIDOR lote 1: grupos del docente titular, filtrados y paginados en la base (16 columnas, la ultima el total). */
    static final String SQL_GRUPOS_PAGINADOS = """
            EXEC dbo.usp_consultar_grupos_docente_paginado
                 @idUsuario = :idUsuario,
                 @busqueda = :busqueda,
                 @idTipoPrograma = :idTipoPrograma,
                 @idGrupo = :idGrupo,
                 @soloPeriodoVigente = :soloPeriodoVigente,
                 @numeroPagina = :numeroPagina,
                 @tamanoPagina = :tamanoPagina,
                 @idCorrelacion = :idCorrelacion
            """;
    static final int COLUMNAS_GRUPOS_PAGINADOS = 16;

    @Override
    public PaginaAsignaturasDocenteProjection consultarAsignaturasDocentePaginadas(final UUID usuarioEjecutor, final String busqueda,
                                                                                  final UUID idTipoPrograma, final UUID idGrupo,
                                                                                  final boolean soloPeriodoVigente,
                                                                                  final int pagina, final int tamano) {
        final UUID correlationId = CorrelationIdContext.require();
        return JpaQueryExecutor.execute("consultarAsignaturasDocentePaginadas",
                "No fue posible consultar los grupos del docente desde base de datos.", () -> {
                    final List<?> filas = gruposPaginados(usuarioEjecutor, busqueda, idTipoPrograma, idGrupo, soloPeriodoVigente, pagina, tamano, correlationId);
                    long total = 0;
                    final List<AsignaturaDocenteProjection> grupos = new java.util.ArrayList<>();
                    for (final Object fila : filas) {
                        final Object[] c = (Object[]) fila;
                        if (c.length != COLUMNAS_GRUPOS_PAGINADOS) {
                            throw new IllegalStateException("usp_consultar_grupos_docente_paginado debe devolver "
                                    + COLUMNAS_GRUPOS_PAGINADOS + " columnas.");
                        }
                        grupos.add(new AsignaturaDocenteProjection(NativeRowValues.uuid(c[0]), NativeRowValues.texto(c[1]),
                                NativeRowValues.uuid(c[3]), NativeRowValues.texto(c[4]), NativeRowValues.uuid(c[6]),
                                NativeRowValues.texto(c[7]), NativeRowValues.uuid(c[8]), NativeRowValues.texto(c[9]),
                                enteroONulo(c[10]), enteroONulo(c[11]), NativeRowValues.texto(c[12]), NativeRowValues.uuid(c[13]),
                                NativeRowValues.texto(c[14]), NativeRowValues.texto(c[2])));
                        total = NativeRowValues.entero(c[15]);
                    }
                    // E2E F2: una pagina fuera de rango no trae filas y COUNT(*) OVER() daria 0; se lee el total con la pagina 1 de una fila.
                    if (grupos.isEmpty() && pagina > 1) {
                        final List<?> primera = gruposPaginados(usuarioEjecutor, busqueda, idTipoPrograma, idGrupo, soloPeriodoVigente, 1, 1, correlationId);
                        if (!primera.isEmpty()) {
                            total = NativeRowValues.entero(((Object[]) primera.getFirst())[COLUMNAS_GRUPOS_PAGINADOS - 1]);
                        }
                    }
                    return new PaginaAsignaturasDocenteProjection(grupos, total);
                }, DbCodeTranslator::traducir);
    }

    private List<?> gruposPaginados(final UUID usuarioEjecutor, final String busqueda, final UUID idTipoPrograma, final UUID idGrupo,
                                    final boolean soloPeriodoVigente, final int pagina, final int tamano, final UUID correlationId) {
        return entityManager.createNativeQuery(SQL_GRUPOS_PAGINADOS)
                .setParameter("idUsuario", usuarioEjecutor)
                .setParameter("busqueda", busqueda)
                .setParameter("idTipoPrograma", idTipoPrograma)
                .setParameter("idGrupo", idGrupo)
                .setParameter("soloPeriodoVigente", soloPeriodoVigente)
                .setParameter("numeroPagina", pagina)
                .setParameter("tamanoPagina", tamano)
                .setParameter("idCorrelacion", correlationId)
                .getResultList();
    }

    private static Integer enteroONulo(final Object valor) {
        return valor == null ? null : NativeRowValues.entero(valor);
    }
}
