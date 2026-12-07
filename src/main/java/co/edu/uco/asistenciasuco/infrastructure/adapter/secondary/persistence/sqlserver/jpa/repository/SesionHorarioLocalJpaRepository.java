package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionHorarioLocalRepositoryPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.JpaQueryExecutor;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.NativeRowValues;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * UTC-ZONA-001: job {@code dbo.usp_recalcular_sesiones_futuras_zona} (JPA, {@code EXEC} nativo). Lee cada columna por su
 * NOMBRE ({@link Tuple}); los instantes llegan como {@code DATETIME2} UTC.
 */
@Repository
public class SesionHorarioLocalJpaRepository implements SesionHorarioLocalRepositoryPort {

    static final String SQL_RECALCULAR = "EXEC dbo.usp_recalcular_sesiones_futuras_zona @idCorrelacion = :idCorrelacion";

    private final EntityManager entityManager;

    public SesionHorarioLocalJpaRepository(final EntityManager entityManager) {
        this.entityManager = Objects.requireNonNull(entityManager, "El EntityManager de la hora local de sesiones es obligatorio.");
    }

    @Override
    public List<SesionRecalculada> recalcularSesionesFuturas() {
        final UUID correlacion = CorrelationIdContext.require();
        return JpaQueryExecutor.execute("recalcularSesionesFuturasZona",
                "No fue posible recalcular las sesiones futuras con la zona horaria.", () -> {
                    final var consulta = entityManager.createNativeQuery(SQL_RECALCULAR, Tuple.class);
                    consulta.setParameter("idCorrelacion", correlacion);
                    @SuppressWarnings("unchecked")
                    final List<Tuple> filas = consulta.getResultList();
                    final List<SesionRecalculada> recalculadas = new ArrayList<>(filas.size());
                    for (final Tuple f : filas) {
                        recalculadas.add(new SesionRecalculada(
                                NativeRowValues.uuid(f.get("idSesion")),
                                NativeRowValues.uuid(f.get("idGrupo")),
                                NativeRowValues.instanteUtc(f.get("fechaHoraInicioAnteriorUtc")),
                                NativeRowValues.instanteUtc(f.get("fechaHoraFinAnteriorUtc")),
                                NativeRowValues.instanteUtc(f.get("fechaHoraInicioUtc")),
                                NativeRowValues.instanteUtc(f.get("fechaHoraFinUtc"))));
                    }
                    return recalculadas;
                });
    }
}
