package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaProjection;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.JpaQueryExecutor;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.NativeRowValues;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * PAG-SERVIDOR lote 3: ejecuta un SP {@code *_paginado} de solo lectura cuya ultima columna es {@code totalRegistros}. Agrega
 * {@code idCorrelacion}, exige el numero de columnas del contrato y traduce los codigos de la base (SEC_001 -&gt; 403, PAG_001 -&gt; 400).
 */
final class PaginaNativaSp {

    private PaginaNativaSp() {
    }

    static <T> PaginaProjection<T> ejecutar(final EntityManager entityManager, final String operacion, final String mensajeError,
                                            final String sql, final Map<String, Object> parametros, final int columnas,
                                            final Function<Object[], T> mapeo) {
        return JpaQueryExecutor.execute(operacion, mensajeError, () -> {
            final Query consulta = entityManager.createNativeQuery(sql);
            parametros.forEach(consulta::setParameter);
            consulta.setParameter("idCorrelacion", CorrelationIdContext.require());
            long total = 0;
            final List<T> elementos = new ArrayList<>();
            for (final Object fila : consulta.getResultList()) {
                final Object[] c = (Object[]) fila;
                if (c.length != columnas) {
                    throw new IllegalStateException(operacion + ": el procedimiento debe devolver " + columnas + " columnas.");
                }
                elementos.add(mapeo.apply(c));
                total = NativeRowValues.entero(c[columnas - 1]);
            }
            return new PaginaProjection<>(elementos, total);
        }, DbCodeTranslator::traducir);
    }
}
