package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionHorarioLocalRepositoryPort.SesionRecalculada;
import co.edu.uco.asistenciasuco.crosscutting.exception.CrosscuttingException;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error.DatabaseOperationException;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.Query;
import jakarta.persistence.Tuple;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** UTC-ZONA-001: adaptador JPA de {@code usp_recalcular_sesiones_futuras_zona}; la paridad real la certifica la suite de BD. */
class SesionHorarioLocalJpaRepositoryTest {

    private static final UUID CORRELACION = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID SESION = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID GRUPO = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");

    private final EntityManager entityManager = mock(EntityManager.class);
    private final Query query = mock(Query.class);
    private SesionHorarioLocalJpaRepository repositorio;

    @BeforeEach
    void preparar() {
        CorrelationIdContext.set(CORRELACION);
        repositorio = new SesionHorarioLocalJpaRepository(entityManager);
        when(entityManager.createNativeQuery(anyString(), any(Class.class))).thenReturn(query);
        when(query.setParameter(anyString(), any())).thenReturn(query);
    }

    @AfterEach
    void limpiar() {
        CorrelationIdContext.clear();
    }

    @Test
    void ejecuta_el_sp_con_la_correlacion_y_mapea_las_sesiones_por_nombre_de_columna() {
        final Tuple fila = mock(Tuple.class);
        when(fila.get("idSesion")).thenReturn(SESION.toString());
        when(fila.get("idGrupo")).thenReturn(GRUPO);
        when(fila.get("fechaHoraInicioAnteriorUtc")).thenReturn(LocalDateTime.parse("2027-03-01T13:00:00"));
        when(fila.get("fechaHoraFinAnteriorUtc")).thenReturn(LocalDateTime.parse("2027-03-01T15:00:00"));
        when(fila.get("fechaHoraInicioUtc")).thenReturn(LocalDateTime.parse("2027-03-01T14:00:00"));
        when(fila.get("fechaHoraFinUtc")).thenReturn(LocalDateTime.parse("2027-03-01T16:00:00"));
        when(query.getResultList()).thenReturn(List.of(fila));

        final List<SesionRecalculada> recalculadas = repositorio.recalcularSesionesFuturas();

        verify(entityManager).createNativeQuery(SesionHorarioLocalJpaRepository.SQL_RECALCULAR, Tuple.class);
        verify(query).setParameter("idCorrelacion", CORRELACION);
        assertEquals(List.of(new SesionRecalculada(SESION, GRUPO,
                Instant.parse("2027-03-01T13:00:00Z"), Instant.parse("2027-03-01T15:00:00Z"),
                Instant.parse("2027-03-01T14:00:00Z"), Instant.parse("2027-03-01T16:00:00Z"))), recalculadas);
    }

    @Test
    void sin_sesiones_recalculadas_devuelve_lista_vacia() {
        when(query.getResultList()).thenReturn(List.of());

        assertTrue(repositorio.recalcularSesionesFuturas().isEmpty());
    }

    @Test
    void un_fallo_de_persistencia_se_traduce_a_error_tecnico() {
        when(query.getResultList()).thenThrow(new PersistenceException("SYS_001"));

        assertThrows(DatabaseOperationException.class, () -> repositorio.recalcularSesionesFuturas());
    }

    @Test
    void sin_correlacion_no_ejecuta_y_exige_el_entity_manager() {
        CorrelationIdContext.clear();
        assertThrows(CrosscuttingException.class, () -> repositorio.recalcularSesionesFuturas());
        assertThrows(NullPointerException.class, () -> new SesionHorarioLocalJpaRepository(null));
    }
}
