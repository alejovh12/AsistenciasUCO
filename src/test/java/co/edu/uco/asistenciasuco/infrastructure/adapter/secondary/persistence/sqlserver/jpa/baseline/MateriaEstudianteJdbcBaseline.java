package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.baseline;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.MateriaEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.MateriaEstudianteProjection;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.mapping.JdbcBaselineValueMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class MateriaEstudianteJdbcBaseline implements MateriaEstudianteQueryPort {

    private final NamedParameterJdbcOperations jdbcOperations;

    public MateriaEstudianteJdbcBaseline(final NamedParameterJdbcOperations jdbcOperations) {
        this.jdbcOperations = Objects.requireNonNull(jdbcOperations, "NamedParameterJdbcOperations es obligatorio.");
    }

    @Override
    public List<MateriaEstudianteProjection> consultarMateriasEstudiante(final UUID idEstudiante) {
        // E2E H-18 (migracion 94): ademas de la inscrita, lista la cancelada por inasistencia y la retirada de grupos habilitados (periodo vigente),
        // con el estado de la matricula; las activas primero. Los codigos salen de los parametros, como en el SP.
        return jdbcOperations.query("""
                SELECT DISTINCT a.id AS idAsignatura, a.nombre AS nombreAsignatura, g.id AS idGrupo, g.nombre AS nombreGrupo,
                       a.credito AS creditos, eg.codigoEstadoEstudiante AS codigoEstado, eg.nombreEstadoEstudiante AS nombreEstado,
                       CAST(IIF(eg.codigoEstadoEstudiante = CAST(dbo.ufn_obtener_parametro('MATRICULA', 'ESTADO_INSCRITA') AS NVARCHAR(10)), 1, 0) AS BIT) AS esActiva
                FROM dbo.uv_estudiante_grupo eg
                INNER JOIN dbo.uv_grupo g ON g.id = eg.idGrupo
                INNER JOIN dbo.uv_asignatura a ON a.id = g.idAsignatura
                WHERE eg.idEstudiante = :idEstudiante
                  AND (eg.codigoEstadoEstudiante = CAST(dbo.ufn_obtener_parametro('MATRICULA', 'ESTADO_INSCRITA') AS NVARCHAR(10))
                       OR (eg.codigoEstadoEstudiante IN (CAST(dbo.ufn_obtener_parametro('MATRICULA', 'ESTADO_CANCELADA_INASISTENCIA') AS NVARCHAR(10)),
                                                         CAST(dbo.ufn_obtener_parametro('MATRICULA', 'ESTADO_RETIRADA') AS NVARCHAR(10)))
                           AND g.grupoEstaHablitado = 1))
                ORDER BY esActiva DESC, a.nombre, g.nombre
                """, new MapSqlParameterSource("idEstudiante", idEstudiante), (rs, rowNum) -> new MateriaEstudianteProjection(
                JdbcBaselineValueMapper.toUuid(rs.getObject("idAsignatura")),
                JdbcBaselineValueMapper.toString(rs.getObject("nombreAsignatura")),
                JdbcBaselineValueMapper.toUuid(rs.getObject("idGrupo")),
                JdbcBaselineValueMapper.toString(rs.getObject("nombreGrupo")),
                // CULM-001 D.9-a (F-EST-006): el SP productivo devuelve los creditos de la asignatura como quinta columna.
                JdbcBaselineValueMapper.toInteger(rs.getObject("creditos")),
                JdbcBaselineValueMapper.toString(rs.getObject("codigoEstado")).strip(),
                JdbcBaselineValueMapper.toString(rs.getObject("nombreEstado")).strip(),
                rs.getBoolean("esActiva")
        ));
    }

    /** PAG-SERVIDOR lote 1: la linea base JDBC solo cubre la consulta no paginada. */
    @Override
    public co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaMateriasEstudianteProjection consultarMateriasEstudiantePaginadas(
            final java.util.UUID usuarioEjecutor, final String busqueda, final int pagina, final int tamano) {
        throw new UnsupportedOperationException("La linea base JDBC no cubre la consulta paginada.");
    }
}


