package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.baseline;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.AsignaturaDocenteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.AsignaturaDocenteProjection;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.mapping.JdbcBaselineValueMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class AsignaturaDocenteJdbcBaseline implements AsignaturaDocenteQueryPort {

    private final NamedParameterJdbcOperations jdbcOperations;

    public AsignaturaDocenteJdbcBaseline(final NamedParameterJdbcOperations jdbcOperations) {
        this.jdbcOperations = Objects.requireNonNull(jdbcOperations, "NamedParameterJdbcOperations es obligatorio.");
    }

    @Override
    public List<AsignaturaDocenteProjection> consultarAsignaturasDocente(final UUID idDocente) {
        return jdbcOperations.query("""
                SELECT DISTINCT d.idAsignatura, d.nombreAsignatura, d.idGrupo, d.nombreGrupo, d.idPrograma, d.nombrePrograma,
                       p.idTipoPrograma, p.nombreTipoPrograma, g.estudiantesActivos, g.capacidadMaximaPermitida,
                       d.nombreCompleto AS nombreDocente, g.idPeriodoAcademico, pa.nombre AS nombrePeriodoAcademico
                FROM dbo.uv_docente d
                LEFT JOIN dbo.uv_programa p ON p.id = d.idPrograma
                 LEFT JOIN dbo.uv_grupo g ON g.id = d.idGrupo
                 LEFT JOIN dbo.uv_periodo_academico pa ON pa.id = g.idPeriodoAcademico
                WHERE d.id = :idDocente
                ORDER BY d.nombreAsignatura, d.nombreGrupo
                """, new MapSqlParameterSource("idDocente", idDocente), (rs, rowNum) -> new AsignaturaDocenteProjection(
                JdbcBaselineValueMapper.toUuid(rs.getObject("idAsignatura")),
                JdbcBaselineValueMapper.toString(rs.getObject("nombreAsignatura")),
                JdbcBaselineValueMapper.toUuid(rs.getObject("idGrupo")),
                JdbcBaselineValueMapper.toString(rs.getObject("nombreGrupo")),
                JdbcBaselineValueMapper.toUuid(rs.getObject("idPrograma")),
                JdbcBaselineValueMapper.toString(rs.getObject("nombrePrograma")),
                JdbcBaselineValueMapper.toUuid(rs.getObject("idTipoPrograma")),
                JdbcBaselineValueMapper.toString(rs.getObject("nombreTipoPrograma")),
                (Integer) rs.getObject("estudiantesActivos"),
                // VAL-PRU-04: la proyeccion productiva agrego el cupo del grupo (APP-04); el oraculo lo lee de uv_grupo.
                JdbcBaselineValueMapper.toInteger(rs.getObject("capacidadMaximaPermitida")),
                // E2E H-56: nombre completo del docente titular (uv_docente.nombreCompleto)
                JdbcBaselineValueMapper.toString(rs.getObject("nombreDocente")),
                // E2E H-32/H-33: la proyeccion productiva agrego el periodo del grupo; el oraculo lo lee de uv_grupo y uv_periodo_academico.
                JdbcBaselineValueMapper.toUuid(rs.getObject("idPeriodoAcademico")),
                JdbcBaselineValueMapper.toString(rs.getObject("nombrePeriodoAcademico"))
        ));
    }

    /** PAG-SERVIDOR lote 1: la linea base JDBC solo cubre la consulta no paginada. */
    @Override
    public co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaAsignaturasDocenteProjection consultarAsignaturasDocentePaginadas(
            final java.util.UUID usuarioEjecutor, final String busqueda, final java.util.UUID idTipoPrograma, final java.util.UUID idGrupo,
            final boolean soloPeriodoVigente, final int pagina, final int tamano) {
        throw new UnsupportedOperationException("La linea base JDBC no cubre la consulta paginada.");
    }
}


