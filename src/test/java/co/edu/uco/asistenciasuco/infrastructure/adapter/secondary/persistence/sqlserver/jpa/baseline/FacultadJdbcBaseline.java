package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.baseline;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.FacultadQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.FacultadProjection;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.mapping.JdbcBaselineValueMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class FacultadJdbcBaseline implements FacultadQueryPort {

    private final NamedParameterJdbcOperations jdbcOperations;

    public FacultadJdbcBaseline(final NamedParameterJdbcOperations jdbcOperations) {
        this.jdbcOperations = Objects.requireNonNull(jdbcOperations, "NamedParameterJdbcOperations es obligatorio.");
    }

    @Override
    public List<FacultadProjection> consultarFacultades() {
        return jdbcOperations.query("""
                SELECT id, nombreFacultad, idInstitucion, nombreInstitucion, idDecano, nombreCompletoDecano,
                       estaActivaFacultad, estaActivaTextoFacultad, totalProgramas, totalEstudiantes
                FROM dbo.uv_facultad_resumen
                ORDER BY nombreInstitucion, nombreFacultad, id
                """, (rs, rowNum) -> mapFacultad(rs.getObject("id"),
                rs.getObject("nombreFacultad"),
                rs.getObject("idInstitucion"),
                rs.getObject("nombreInstitucion"),
                rs.getObject("idDecano"),
                rs.getObject("nombreCompletoDecano"),
                rs.getObject("estaActivaFacultad"),
                rs.getObject("estaActivaTextoFacultad"),
                rs.getObject("totalProgramas"),
                rs.getObject("totalEstudiantes")
        ));
    }

    @Override
    public Optional<FacultadProjection> consultarFacultadPorId(final UUID idFacultad) {
        final List<FacultadProjection> result = jdbcOperations.query("""
                SELECT id, nombreFacultad, idInstitucion, nombreInstitucion, idDecano, nombreCompletoDecano,
                       estaActivaFacultad, estaActivaTextoFacultad, totalProgramas, totalEstudiantes
                FROM dbo.uv_facultad_resumen
                WHERE id = :idFacultad
                """, new MapSqlParameterSource("idFacultad", idFacultad), (rs, rowNum) -> mapFacultad(
                rs.getObject("id"),
                rs.getObject("nombreFacultad"),
                rs.getObject("idInstitucion"),
                rs.getObject("nombreInstitucion"),
                rs.getObject("idDecano"),
                rs.getObject("nombreCompletoDecano"),
                rs.getObject("estaActivaFacultad"),
                rs.getObject("estaActivaTextoFacultad"),
                rs.getObject("totalProgramas"),
                rs.getObject("totalEstudiantes")
        ));
        return result.stream().findFirst();
    }

    private static FacultadProjection mapFacultad(
            final Object id,
            final Object nombreFacultad,
            final Object idInstitucion,
            final Object nombreInstitucion,
            final Object idDecano,
            final Object nombreCompletoDecano,
            final Object estaActivaFacultad,
            final Object estaActivaTextoFacultad,
            final Object totalProgramas,
            final Object totalEstudiantes
    ) {
        return new FacultadProjection(
                JdbcBaselineValueMapper.toUuid(id),
                JdbcBaselineValueMapper.toString(nombreFacultad),
                JdbcBaselineValueMapper.toUuid(idInstitucion),
                JdbcBaselineValueMapper.toString(nombreInstitucion),
                JdbcBaselineValueMapper.toUuid(idDecano),
                JdbcBaselineValueMapper.toString(nombreCompletoDecano),
                JdbcBaselineValueMapper.toBoolean(estaActivaFacultad),
                JdbcBaselineValueMapper.toString(estaActivaTextoFacultad),
                totalProgramas == null ? 0 : ((Number) totalProgramas).intValue(),
                totalEstudiantes == null ? 0 : ((Number) totalEstudiantes).intValue()
        );
    }

    /** PAG-SERVIDOR lote 3: la linea base JDBC solo cubre la consulta no paginada. */
    @Override
    public co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaProjection<FacultadProjection> consultarFacultadesPaginadas(
            final java.util.UUID usuarioEjecutor, final String busqueda, final Boolean estaActiva, final int pagina, final int tamano) {
        throw new UnsupportedOperationException("La linea base JDBC no cubre la consulta paginada.");
    }

    /** E2E P3 F5: la linea base JDBC no cubre los indicadores. */
    @Override
    public co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.IndicadoresFacultadesProjection consultarIndicadoresFacultades(
            final java.util.UUID usuarioEjecutor) {
        throw new UnsupportedOperationException("La linea base JDBC no cubre los indicadores de facultades.");
    }
}
