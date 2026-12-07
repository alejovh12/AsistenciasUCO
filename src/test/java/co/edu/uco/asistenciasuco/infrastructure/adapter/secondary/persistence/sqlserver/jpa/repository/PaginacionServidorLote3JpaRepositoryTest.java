package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.procedure.JpaProcedureExecutor;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.Query;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** PAG-SERVIDOR lote 3: facultades, decanos y areas paginados por SP. */
class PaginacionServidorLote3JpaRepositoryTest {

    private static final UUID CORRELATION = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID USUARIO = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private final EntityManager entityManager = mock(EntityManager.class);
    private final Query query = mock(Query.class);
    private final FacultadJpaRepository facultades = new FacultadJpaRepository(entityManager);
    private final DecanoJpaRepository decanos = new DecanoJpaRepository(entityManager, mock(JpaProcedureExecutor.class));
    private final AreaJpaRepository areas = new AreaJpaRepository(entityManager);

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
    void facultades_mapea_las_11_columnas_y_el_total() {
        when(query.getResultList()).thenReturn(List.<Object>of(
                (Object) new Object[]{ID, "Ingenieria", UUID.randomUUID(), "UCO", null, null, Boolean.TRUE, "SI", 4, 120, 7}));

        final var pagina = facultades.consultarFacultadesPaginadas(USUARIO, "inge", Boolean.TRUE, 2, 5);

        verify(entityManager).createNativeQuery(contains("EXEC dbo.usp_consultar_facultades_resumen_paginado"));
        verify(query).setParameter("idUsuario", USUARIO);
        verify(query).setParameter("busqueda", "inge");
        verify(query).setParameter("estaActiva", Boolean.TRUE);
        verify(query).setParameter("numeroPagina", 2);
        verify(query).setParameter("tamanoPagina", 5);
        verify(query).setParameter("idCorrelacion", CORRELATION);
        assertEquals(7, pagina.totalRegistros());
        final var facultad = pagina.elementos().getFirst();
        assertEquals(ID, facultad.id());
        assertEquals("Ingenieria", facultad.nombreFacultad());
        assertNull(facultad.idDecano());
        assertTrue(facultad.estaActivaFacultad());
        assertEquals(4, facultad.totalProgramas());
        assertEquals(120, facultad.totalEstudiantes());
    }

    @Test
    void decanos_mapea_las_14_columnas_y_el_documento_como_texto() {
        when(query.getResultList()).thenReturn(List.<Object>of(
                (Object) new Object[]{ID, UUID.randomUUID(), 1017, "Ana Perez", UUID.randomUUID(), "Ingenieria", 0, "Ana", null,
                        "Perez", null, "ana@uco.edu.co", "CC", 3}));

        final var pagina = decanos.consultarDecanosPaginados(USUARIO, "ana", Boolean.FALSE, 1, 10);

        verify(entityManager).createNativeQuery(contains("EXEC dbo.usp_consultar_decanos_paginado"));
        verify(query).setParameter("estaActivo", Boolean.FALSE);
        assertEquals(3, pagina.totalRegistros());
        final var decano = pagina.elementos().getFirst();
        assertEquals("1017", decano.numeroIdentificacion());
        assertFalse(decano.estaActivoDecano());
        assertEquals("ana@uco.edu.co", decano.correo());
        assertEquals("CC", decano.tipoIdentificacion());
    }

    @Test
    void areas_mapea_las_5_columnas_y_sin_filas_es_pagina_vacia() {
        when(query.getResultList()).thenReturn(List.<Object>of((Object) new Object[]{ID, "ISW", "Software", 1, 1}));

        final var pagina = areas.consultarAreasPaginadas(USUARIO, "soft", 1, 10);

        verify(entityManager).createNativeQuery(contains("EXEC dbo.usp_consultar_areas_paginado"));
        assertEquals(1, pagina.totalRegistros());
        assertEquals("ISW", pagina.elementos().getFirst().codigo());
        assertTrue(pagina.elementos().getFirst().estaActiva());

        when(query.getResultList()).thenReturn(List.of());
        final var vacia = areas.consultarAreasPaginadas(USUARIO, null, 1, 10);
        assertTrue(vacia.elementos().isEmpty());
        assertEquals(0, vacia.totalRegistros());
    }

    @Test
    void columnas_distintas_es_fallo_tecnico() {
        when(query.getResultList()).thenReturn(List.<Object>of((Object) new Object[]{ID, "x"}));

        assertThrows(RuntimeException.class, () -> areas.consultarAreasPaginadas(USUARIO, null, 1, 10));
        assertThrows(RuntimeException.class, () -> facultades.consultarFacultadesPaginadas(USUARIO, null, null, 1, 10));
        assertThrows(RuntimeException.class, () -> decanos.consultarDecanosPaginados(USUARIO, null, null, 1, 10));
    }

    @Test
    void traduce_sec_001_a_403_y_pag_001_a_400() {
        when(query.getResultList()).thenThrow(new PersistenceException("DBCODE=SEC_001|rbac"));
        assertThrows(ForbiddenException.class, () -> decanos.consultarDecanosPaginados(USUARIO, null, null, 1, 10));

        doThrow(new PersistenceException("DBCODE=PAG_001|pagina")).when(query).getResultList();
        assertThrows(ValidationException.class, () -> facultades.consultarFacultadesPaginadas(USUARIO, null, null, 0, 10));
    }
}
