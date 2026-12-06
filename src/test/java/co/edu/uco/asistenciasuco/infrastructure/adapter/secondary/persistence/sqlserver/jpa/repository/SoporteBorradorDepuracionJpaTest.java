package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteArchivoMetadataPort.SoporteMetadataNoDisponibleException;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteArchivoMetadataPort.SoporteMetadataRechazadaException;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteBorradorDepuracionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteBorradorDepuracionPort.SoporteBorradorVencido;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.SpSoporteBorradorVencidoEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.procedure.JpaProcedureExecutor;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.Query;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * DEUDA-001 P3 (TD-CULM001-D-04): adaptador JPA de {@code usp_consultar_soportes_borrador_vencidos} y
 * {@code usp_marcar_soporte_huerfano} (PLAN 2.2). Lo implementa {@link SoporteArchivoJpaRepository} (sin repositorio nuevo, para no
 * alterar el conteo de {@code JpaRepositoryBeanUniquenessTest}). La paridad real la certifica el IT de contrato de SP.
 */
class SoporteBorradorDepuracionJpaTest {

    private static final UUID CORRELATION = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID FILE = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID OWNER = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");

    private final EntityManager entityManager = mock(EntityManager.class);
    private final Query query = mock(Query.class);
    private SoporteBorradorDepuracionPort repository;

    @BeforeEach
    void preparar() {
        CorrelationIdContext.set(CORRELATION);
        repository = new SoporteArchivoJpaRepository(entityManager, new JpaProcedureExecutor(entityManager));
        when(entityManager.createNativeQuery(anyString())).thenReturn(query);
        when(entityManager.createNativeQuery(anyString(), any(Class.class))).thenReturn(query);
        when(query.setParameter(anyString(), any())).thenReturn(query);
    }

    @AfterEach
    void limpiar() {
        CorrelationIdContext.clear();
    }

    @Test
    void consultar_vencidos_ejecuta_el_sp_con_correlacion_y_maximo_sin_enviar_fecha_de_referencia() {
        when(query.getResultList()).thenReturn(Collections.emptyList());

        assertTrue(repository.consultarVencidos(25).isEmpty());

        verify(entityManager).createNativeQuery(contains("EXEC dbo.usp_consultar_soportes_borrador_vencidos"), any(Class.class));
        verify(query).setParameter("idCorrelacion", CORRELATION);
        verify(query, never()).setParameter(eq("fechaReferenciaUtc"), any());
        verify(query).setParameter("maximoRegistros", 25);
        verify(entityManager, never()).createStoredProcedureQuery(anyString());
    }

    @Test
    void consultar_vencidos_mapea_las_tres_columnas_con_instante_utc_exacto() throws Exception {
        final SpSoporteBorradorVencidoEntity fila = entidad(SpSoporteBorradorVencidoEntity.class);
        poner(fila, "idArchivoSoporte", FILE);
        poner(fila, "usuarioPropietario", OWNER);
        poner(fila, "fechaRegistroUtc", LocalDateTime.parse("2026-11-20T10:15:30.1234567"));
        when(query.getResultList()).thenReturn(List.of(fila));

        final List<SoporteBorradorVencido> vencidos = repository.consultarVencidos(100);

        assertEquals(List.of(new SoporteBorradorVencido(FILE, OWNER, Instant.parse("2026-11-20T10:15:30.1234567Z"))), vencidos);
    }

    @Test
    void consultar_vencidos_con_fallo_tecnico_es_no_disponible() {
        when(query.getResultList()).thenThrow(new PersistenceException("sin conexion"));

        assertThrows(SoporteMetadataNoDisponibleException.class, () -> repository.consultarVencidos(10));
    }

    @Test
    void marcar_huerfano_ejecuta_el_sp_con_id_y_correlacion_sin_enviar_fecha_de_referencia() {
        when(query.getResultList()).thenReturn(Collections.singletonList(new Object[]{CORRELATION, "ok", "", true}));

        repository.marcarHuerfano(FILE);

        verify(entityManager).createNativeQuery(contains("EXEC dbo.usp_marcar_soporte_huerfano"));
        verify(query).setParameter("idArchivoSoporte", FILE);
        verify(query).setParameter("idCorrelacion", CORRELATION);
        verify(query, never()).setParameter(eq("fechaReferenciaUtc"), any());
    }

    @Test
    void marcar_huerfano_rechazado_por_la_db_es_rechazo_definitivo() {
        when(query.getResultList()).thenReturn(Collections.singletonList(new Object[]{CORRELATION, "no elegible", "DBCODE=ARC_007|no elegible", false}));

        final RuntimeException error = assertThrows(RuntimeException.class, () -> repository.marcarHuerfano(FILE));

        assertInstanceOf(SoporteMetadataRechazadaException.class, error);
    }

    @Test
    void marcar_huerfano_con_fallo_de_transporte_es_no_disponible() {
        when(query.getResultList()).thenThrow(new PersistenceException("sin conexion"));

        assertThrows(SoporteMetadataNoDisponibleException.class, () -> repository.marcarHuerfano(FILE));
    }

    private static <T> T entidad(final Class<T> tipo) throws Exception {
        final Constructor<T> constructor = tipo.getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }

    private static void poner(final Object objetivo, final String campo, final Object valor) throws Exception {
        final Field field = objetivo.getClass().getDeclaredField(campo);
        field.setAccessible(true);
        field.set(objetivo, valor);
    }
}
