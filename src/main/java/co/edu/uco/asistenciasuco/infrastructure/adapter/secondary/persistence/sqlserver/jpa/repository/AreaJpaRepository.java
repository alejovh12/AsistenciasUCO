package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaProjection;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.NativeRowValues;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.AreaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.AreaProjection;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.UvAreaEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.mapper.AcademicViewJpaProjectionMapper;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.JpaQueryExecutor;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Objects;

/**
 * Consulta JPA de {@code uv_area} (LB-008 JPA-05). Regla de John (2026-11-04): las areas son un catalogo de solo
 * consulta; se cargan por seed y no hay comandos de escritura.
 */
@Repository
public class AreaJpaRepository implements AreaQueryPort {

    static final String HQL_LISTAR = """
            select a
            from UvAreaEntity a
            order by a.nombre, a.id
            """;

    private final EntityManager entityManager;

    public AreaJpaRepository(final EntityManager entityManager) {
        this.entityManager = Objects.requireNonNull(entityManager, "El EntityManager de areas es obligatorio.");
    }

    @Override
    public List<AreaProjection> consultarAreas() {
        return JpaQueryExecutor.execute(
                "consultarAreas",
                "No fue posible consultar las areas desde base de datos.",
                () -> entityManager.createQuery(HQL_LISTAR, UvAreaEntity.class).getResultList().stream()
                        .map(AcademicViewJpaProjectionMapper::toArea)
                        .toList()
        );
    }

    /** PAG-SERVIDOR lote 3: areas filtradas y paginadas en la base (5 columnas, la ultima el total). */
    static final String SQL_AREAS_PAGINADAS = """
            EXEC dbo.usp_consultar_areas_paginado
                 @idUsuario = :idUsuario,
                 @busqueda = :busqueda,
                 @numeroPagina = :numeroPagina,
                 @tamanoPagina = :tamanoPagina,
                 @idCorrelacion = :idCorrelacion
            """;
    static final int COLUMNAS_AREAS_PAGINADAS = 5;

    @Override
    public PaginaProjection<AreaProjection> consultarAreasPaginadas(final UUID usuarioEjecutor, final String busqueda, final int pagina,
                                                                   final int tamano) {
        final Map<String, Object> parametros = new LinkedHashMap<>();
        parametros.put("idUsuario", usuarioEjecutor);
        parametros.put("busqueda", busqueda);
        parametros.put("numeroPagina", pagina);
        parametros.put("tamanoPagina", tamano);
        return PaginaNativaSp.ejecutar(entityManager, "consultarAreasPaginadas",
                "No fue posible consultar las areas desde base de datos.", SQL_AREAS_PAGINADAS, parametros,
                COLUMNAS_AREAS_PAGINADAS, c -> new AreaProjection(NativeRowValues.uuid(c[0]), NativeRowValues.texto(c[1]),
                        NativeRowValues.texto(c[2]), NativeRowValues.bit(c[3])));
    }
}
