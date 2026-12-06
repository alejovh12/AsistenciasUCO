package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteArchivoMetadataPort.SoporteMetadataNoDisponibleException;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteArchivoMetadataPort.SoporteMetadataRechazadaException;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteHuerfanoBorradoPort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteHuerfanoBorradoPort.SoporteHuerfanoPendiente;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.SpSoporteHuerfanoPendienteBorradoEntity;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * DEUDA-002 C (TD-130): adaptador JPA de {@code usp_consultar_soportes_huerfanos_pendientes_borrado} y
 * {@code usp_marcar_objeto_soporte_borrado}. Lo implementa {@link SoporteArchivoJpaRepository} (sin repositorio nuevo). La paridad
 * real la certifica el IT de contrato de SP.
 */
class SoporteHuerfanoBorradoJpaTest {

    private static final UUID CORRELATION = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID FILE = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID OWNER = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");

    private final EntityManager entityManager = mock(EntityManager.class);
    private final Query query = mock(Query.class);
    private SoporteHuerfanoBorradoPort repository;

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
    void consultar_pendientes_ejecuta_el_sp_con_correlacion_y_maximo() {
        when(query.getResultList()).thenReturn(Collections.emptyList());

        assertTrue(repository.consultarPendientesBorrado(25).isEmpty());

        verify(entityManager).createNativeQuery(contains("EXEC dbo.usp_consultar_soportes_huerfanos_pendientes_borrado"), any(Class.class));
        verify(query).setParameter("idCorrelacion", CORRELATION);
        verify(query).setParameter("maximoRegistros", 25);
        verify(entityManager, never()).createStoredProcedureQuery(anyString());
    }

    @Test
    void consultar_pendientes_mapea_las_tres_columnas_con_instante_utc_exacto() throws Exception {
        final SpSoporteHuerfanoPendienteBorradoEntity fila = entidad(SpSoporteHuerfanoPendienteBorradoEntity.class);
        poner(fila, "idArchivoSoporte", FILE);
        poner(fila, "usuarioPropietario", OWNER);
        poner(fila, "fechaCambioEstadoUtc", LocalDateTime.parse("2026-11-20T10:15:30.1234567"));
        when(query.getResultList()).thenReturn(List.of(fila));

        final List<SoporteHuerfanoPendiente> pendientes = repository.consultarPendientesBorrado(100);

        assertEquals(List.of(new SoporteHuerfanoPendiente(FILE, OWNER, Instant.parse("2026-11-20T10:15:30.1234567Z"))), pendientes);
    }

    @Test
    void consultar_pendientes_con_fallo_tecnico_es_no_disponible() {
        when(query.getResultList()).thenThrow(new PersistenceException("sin conexion"));

        assertThrows(SoporteMetadataNoDisponibleException.class, () -> repository.consultarPendientesBorrado(10));
    }

    @Test
    void marcar_objeto_borrado_ejecuta_el_sp_con_id_y_correlacion() {
        when(query.getResultList()).thenReturn(Collections.singletonList(new Object[]{CORRELATION, "ok", "", true}));

        repository.marcarObjetoBorrado(FILE);

        verify(entityManager).createNativeQuery(contains("EXEC dbo.usp_marcar_objeto_soporte_borrado"));
        verify(query).setParameter("idArchivoSoporte", FILE);
        verify(query).setParameter("idCorrelacion", CORRELATION);
    }

    @Test
    void marcar_objeto_borrado_rechazado_por_la_db_es_rechazo_definitivo() {
        when(query.getResultList()).thenReturn(Collections.singletonList(new Object[]{CORRELATION, "no huerfano", "DBCODE=ARC_008|no huerfano", false}));

        final RuntimeException error = assertThrows(RuntimeException.class, () -> repository.marcarObjetoBorrado(FILE));

        assertInstanceOf(SoporteMetadataRechazadaException.class, error);
    }

    @Test
    void marcar_objeto_borrado_con_fallo_de_transporte_es_no_disponible() {
        when(query.getResultList()).thenThrow(new PersistenceException("sin conexion"));

        assertThrows(SoporteMetadataNoDisponibleException.class, () -> repository.marcarObjetoBorrado(FILE));
    }

    @Test
    void marcar_objeto_borrado_exige_el_id() {
        assertThrows(NullPointerException.class, () -> repository.marcarObjetoBorrado(null));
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
