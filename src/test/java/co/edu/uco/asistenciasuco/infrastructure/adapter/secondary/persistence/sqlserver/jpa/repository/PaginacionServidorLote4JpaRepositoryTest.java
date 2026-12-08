package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.procedure.JpaProcedureExecutor;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.Query;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** PAG-SERVIDOR lote 4: periodos e historial de cierres masivos paginados por SP. */
class PaginacionServidorLote4JpaRepositoryTest {

    private static final UUID CORRELATION = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID USUARIO = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private final EntityManager entityManager = mock(EntityManager.class);
    private final Query query = mock(Query.class);
    private final PeriodoAcademicoJpaRepository periodos = new PeriodoAcademicoJpaRepository(entityManager);
    private final CierrePeriodoJpaRepository cierres = new CierrePeriodoJpaRepository(mock(JpaProcedureExecutor.class), entityManager);

    @BeforeEach
    void preparar() {
        CorrelationIdContext.set(CORRELATION);
        when(entityManager.createNativeQuery(anyString())).thenReturn(query);
        when(query.setParameter(anyString(), any())).thenReturn(query);
    }

    @AfterEach
    void limpiar() {
        CorrelationIdContext.clear();
    }

    @Test
    void periodos_mapea_las_10_columnas_y_el_total() {
        when(query.getResultList()).thenReturn(List.<Object>of(
                (Object) new Object[]{ID, UUID.randomUUID(), "UCO", "2027-1", "20271", LocalDate.of(2027, 1, 20),
                        java.sql.Date.valueOf("2027-06-10"), 2027, "PLANEACION", 9},
                (Object) new Object[]{UUID.randomUUID(), null, "UCO", "2026-2", null, null, null, null, "CERRADO", 9}));

        final var pagina = periodos.consultarPeriodosAcademicosPaginados(USUARIO, "2027", "PLANEACION", 2, 5);

        verify(entityManager).createNativeQuery(contains("EXEC dbo.usp_consultar_periodos_academicos_consulta_paginado"));
        verify(query).setParameter("idUsuario", USUARIO);
        verify(query).setParameter("busqueda", "2027");
        verify(query).setParameter("estado", "PLANEACION");
        verify(query).setParameter("numeroPagina", 2);
        verify(query).setParameter("tamanoPagina", 5);
        verify(query).setParameter("idCorrelacion", CORRELATION);
        assertEquals(9, pagina.totalRegistros());
        final var periodo = pagina.elementos().getFirst();
        assertEquals(ID, periodo.id());
        assertEquals("2027-1", periodo.nombre());
        assertEquals(LocalDate.of(2027, 6, 10), periodo.fechaFin());
        assertEquals(2027, periodo.anio());
        assertEquals("PLANEACION", periodo.estado());
        assertNull(pagina.elementos().get(1).anio());
        assertNull(pagina.elementos().get(1).fechaInicio());
    }

    @Test
    void historial_mapea_el_metadato_como_la_lista_completa() {
        final OffsetDateTime fecha = OffsetDateTime.of(2026, 12, 1, 15, 0, 0, 0, ZoneOffset.UTC);
        when(query.getResultList()).thenReturn(List.<Object>of(
                (Object) new Object[]{ID, "2026-2", fecha, "{\"procesados\":10,\"canceladosPorInasistencia\":3,\"materiasAfectadas\":4}",
                        "SUCCESS", "admin-1", 12},
                (Object) new Object[]{UUID.randomUUID(), null, null, "{\"procesados\":2,\"reprobadosPorFallas\":1}", "OTRO", " ", 12}));

        final var pagina = cierres.consultarHistorialCierresPaginado(USUARIO, 1, 2);

        verify(entityManager).createNativeQuery(contains("EXEC dbo.usp_consultar_historial_cierres_masivos_paginado"));
        verify(query).setParameter("idUsuario", USUARIO);
        verify(query).setParameter("numeroPagina", 1);
        verify(query).setParameter("tamanoPagina", 2);
        assertEquals(12, pagina.totalRegistros());
        final var primero = pagina.elementos().getFirst();
        assertEquals(fecha, primero.fechaEjecucion());
        assertEquals(10, primero.totalEstudiantesProcesados());
        assertEquals(3, primero.totalReprobadosFallas());
        assertEquals(7, primero.totalAprobadosAsistencia());
        assertEquals(4, primero.totalMateriasAfectadas());
        assertEquals("COMPLETADO", primero.estado());
        final var segundo = pagina.elementos().get(1);
        assertEquals("Periodo", segundo.periodoCodigo());
        assertEquals(1, segundo.totalReprobadosFallas());
        assertEquals("CON_ALERTAS", segundo.estado());
        assertEquals("ADMIN_SISTEMA", segundo.ejecutadoPor());
    }

    @Test
    void columnas_distintas_y_sec_001() {
        when(query.getResultList()).thenReturn(List.<Object>of((Object) new Object[]{ID, "x"}));
        assertThrows(RuntimeException.class, () -> periodos.consultarPeriodosAcademicosPaginados(USUARIO, null, null, 1, 10));
        assertThrows(RuntimeException.class, () -> cierres.consultarHistorialCierresPaginado(USUARIO, 1, 10));

        when(query.getResultList()).thenThrow(new PersistenceException("DBCODE=SEC_001|rbac"));
        assertThrows(ForbiddenException.class, () -> cierres.consultarHistorialCierresPaginado(USUARIO, 1, 10));
    }
}
