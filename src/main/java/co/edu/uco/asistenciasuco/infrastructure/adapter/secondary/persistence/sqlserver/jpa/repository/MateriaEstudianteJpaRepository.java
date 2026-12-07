package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.MateriaEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.MateriaEstudianteProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaMateriasEstudianteProjection;
import co.edu.uco.asistenciasuco.crosscutting.exception.CrosscuttingException;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.JpaQueryExecutor;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.NativeRowValues;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Materias del estudiante autenticado (LB-008 JPA-05) sobre {@code usp_consultar_materias_estudiante} (CULM-001 A.2-11):
 * el SP resuelve el estudiante desde el usuario ejecutor y solo cuenta la matricula inscrita
 * ({@code MATRICULA/ESTADO_INSCRITA}) y, E2E H-18, las canceladas por inasistencia y las retiradas del periodo vigente, con su estado
 * (columnas 6 a 8); {@code I}, {@code CVP} y {@code F} no aparecen. Quien cuente materias debe usar solo {@code esMatriculaActiva}.
 */
@Repository
public class MateriaEstudianteJpaRepository implements MateriaEstudianteQueryPort {

    static final String SQL_MATERIAS = """
            EXEC dbo.usp_consultar_materias_estudiante
                 @idUsuarioEjecutor = :idUsuarioEjecutor,
                 @idCorrelacion = :idCorrelacion
            """;
    static final int COLUMNAS_MATERIAS = 8;

    private final EntityManager entityManager;

    public MateriaEstudianteJpaRepository(final EntityManager entityManager) {
        this.entityManager = Objects.requireNonNull(entityManager, "El EntityManager de materias de estudiante es obligatorio.");
    }

    @Override
    public List<MateriaEstudianteProjection> consultarMateriasEstudiante(final UUID usuarioEjecutor) {
        if (usuarioEjecutor == null) {
            throw new CrosscuttingException("El usuario ejecutor de la consulta de materias es obligatorio.");
        }
        final UUID correlationId = CorrelationIdContext.require();
        return JpaQueryExecutor.execute(
                "consultarMateriasEstudiante",
                "No fue posible consultar las materias del estudiante desde base de datos.",
                () -> ((List<?>) entityManager.createNativeQuery(SQL_MATERIAS)
                        .setParameter("idUsuarioEjecutor", usuarioEjecutor)
                        .setParameter("idCorrelacion", correlationId)
                        .getResultList()).stream()
                        .map(Object[].class::cast)
                        .map(MateriaEstudianteJpaRepository::toProjection)
                        .toList(),
                DbCodeTranslator::traducir
        );
    }

    /** PAG-SERVIDOR lote 1: las mismas materias, buscadas y paginadas en la base (11 columnas, la ultima el total). */
    static final String SQL_MATERIAS_PAGINADAS = """
            EXEC dbo.usp_consultar_materias_estudiante_paginado
                 @idUsuario = :idUsuario,
                 @busqueda = :busqueda,
                 @numeroPagina = :numeroPagina,
                 @tamanoPagina = :tamanoPagina,
                 @idCorrelacion = :idCorrelacion
            """;
    static final int COLUMNAS_MATERIAS_PAGINADAS = 11;

    @Override
    public PaginaMateriasEstudianteProjection consultarMateriasEstudiantePaginadas(final UUID usuarioEjecutor, final String busqueda,
                                                                                  final int pagina, final int tamano) {
        if (usuarioEjecutor == null) {
            throw new CrosscuttingException("El usuario ejecutor de la consulta de materias es obligatorio.");
        }
        final UUID correlationId = CorrelationIdContext.require();
        return JpaQueryExecutor.execute(
                "consultarMateriasEstudiantePaginadas",
                "No fue posible consultar las materias del estudiante desde base de datos.",
                () -> {
                    final List<?> filas = entityManager.createNativeQuery(SQL_MATERIAS_PAGINADAS)
                            .setParameter("idUsuario", usuarioEjecutor)
                            .setParameter("busqueda", busqueda)
                            .setParameter("numeroPagina", pagina)
                            .setParameter("tamanoPagina", tamano)
                            .setParameter("idCorrelacion", correlationId)
                            .getResultList();
                    long total = 0;
                    final List<MateriaEstudianteProjection> materias = new ArrayList<>();
                    for (final Object fila : filas) {
                        final Object[] f = (Object[]) fila;
                        if (f.length != COLUMNAS_MATERIAS_PAGINADAS) {
                            throw new IllegalStateException("Las materias paginadas del estudiante devolvieron " + f.length
                                    + " columnas; se esperaban " + COLUMNAS_MATERIAS_PAGINADAS + ".");
                        }
                        final MateriaEstudianteProjection base = toProjection(java.util.Arrays.copyOf(f, COLUMNAS_MATERIAS));
                        materias.add(new MateriaEstudianteProjection(base.idAsignatura(), base.nombreAsignatura(), base.idGrupo(),
                                base.nombreGrupo(), base.creditos(), base.codigoEstadoMatricula(), base.nombreEstadoMatricula(),
                                base.esMatriculaActiva(), texto(f[8]), texto(f[9])));
                        total = NativeRowValues.entero(f[10]);
                    }
                    return new PaginaMateriasEstudianteProjection(materias, total);
                },
                DbCodeTranslator::traducir
        );
    }

    private static MateriaEstudianteProjection toProjection(final Object[] f) {
        if (f.length != COLUMNAS_MATERIAS) {
            throw new IllegalStateException("Las materias del estudiante devolvieron " + f.length + " columnas; se esperaban "
                    + COLUMNAS_MATERIAS + ".");
        }
        return new MateriaEstudianteProjection(NativeRowValues.uuid(f[0]), texto(f[1]), NativeRowValues.uuid(f[2]), texto(f[3]),
                f[4] == null ? null : NativeRowValues.entero(f[4]), texto(f[5]), texto(f[6]), NativeRowValues.bit(f[7]));
    }

    private static String texto(final Object valor) {
        return valor == null ? null : valor.toString().strip();
    }
}
