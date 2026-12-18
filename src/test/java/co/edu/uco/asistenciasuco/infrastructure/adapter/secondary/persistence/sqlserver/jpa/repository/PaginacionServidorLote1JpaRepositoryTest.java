package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.crosscutting.exception.CrosscuttingException;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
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

/** PAG-SERVIDOR lote 1: grupos del docente y materias del estudiante paginados por SP. */
class PaginacionServidorLote1JpaRepositoryTest {

    private static final UUID CORRELATION = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID USUARIO = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID GRUPO = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID TIPO = UUID.fromString("44444444-4444-4444-4444-444444444444");

    private final EntityManager entityManager = mock(EntityManager.class);
    private final Query query = mock(Query.class);
    private final AsignaturaDocenteJpaRepository docente = new AsignaturaDocenteJpaRepository(entityManager);
    private final MateriaEstudianteJpaRepository estudiante = new MateriaEstudianteJpaRepository(entityManager);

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
    void grupos_del_docente_mapea_las_16_columnas_y_el_total() {
        when(query.getResultList()).thenReturn(List.<Object>of(
                (Object) new Object[]{UUID.randomUUID(), "Calculo", 101, GRUPO.toString(), "G1", 1, UUID.randomUUID(), "Sistemas", TIPO, "Pregrado",
                        12, null, "Ana", UUID.randomUUID(), "2026-2", 31}));

        final var pagina = docente.consultarAsignaturasDocentePaginadas(USUARIO, "calc", TIPO, GRUPO, true, 2, 15);

        verify(entityManager).createNativeQuery(contains("EXEC dbo.usp_consultar_grupos_docente_paginado"));
        verify(query).setParameter("idUsuario", USUARIO);
        verify(query).setParameter("busqueda", "calc");
        verify(query).setParameter("idTipoPrograma", TIPO);
        verify(query).setParameter("idGrupo", GRUPO);
        // N-04: el inicio del docente pide solo el periodo vigente
        verify(query).setParameter("soloPeriodoVigente", true);
        verify(query).setParameter("numeroPagina", 2);
        verify(query).setParameter("tamanoPagina", 15);
        verify(query).setParameter("idCorrelacion", CORRELATION);
        assertEquals(31, pagina.totalRegistros());
        final var grupo = pagina.grupos().getFirst();
        assertEquals(GRUPO, grupo.idGrupo());
        assertEquals("101", grupo.codigoAsignatura());
        assertEquals(12, grupo.estudiantesActivos());
        assertNull(grupo.capacidadMaximaPermitida());
        assertEquals("2026-2", grupo.nombrePeriodoAcademico());
    }

    @Test
    void grupos_sin_filas_es_pagina_vacia_y_columnas_distintas_es_fallo_tecnico() {
        when(query.getResultList()).thenReturn(List.of());
        final var vacia = docente.consultarAsignaturasDocentePaginadas(USUARIO, null, null, null, false, 1, 20);
        assertTrue(vacia.grupos().isEmpty());
        verify(query).setParameter("soloPeriodoVigente", false);
        assertEquals(0, vacia.totalRegistros());

        when(query.getResultList()).thenReturn(List.<Object>of((Object) new Object[]{GRUPO}));
        assertThrows(RuntimeException.class, () -> docente.consultarAsignaturasDocentePaginadas(USUARIO, null, null, null, false, 1, 20));
    }

    @Test
    void grupos_traduce_sec_001_a_403_y_pag_001_a_400() {
        when(query.getResultList()).thenThrow(new PersistenceException("DBCODE=SEC_001|rbac"));
        assertThrows(ForbiddenException.class, () -> docente.consultarAsignaturasDocentePaginadas(USUARIO, null, null, null, false, 1, 20));

        doThrow(new PersistenceException("DBCODE=PAG_001|pagina")).when(query).getResultList();
        assertThrows(ValidationException.class, () -> docente.consultarAsignaturasDocentePaginadas(USUARIO, null, null, null, false, 0, 20));
    }

    @Test
    void materias_del_estudiante_mapea_las_11_columnas_y_el_total() {
        when(query.getResultList()).thenReturn(List.<Object>of(
                new Object[]{UUID.randomUUID(), "Calculo ", GRUPO, "G1", 3, "I", "Inscrita", Boolean.TRUE, 101, "Ana Perez", 16},
                new Object[]{UUID.randomUUID(), "Fisica", UUID.randomUUID(), "G2", null, "R", "Retirada", 0, "FIS", null, 16}));

        final var pagina = estudiante.consultarMateriasEstudiantePaginadas(USUARIO, "ana", 1, 15);

        verify(entityManager).createNativeQuery(contains("EXEC dbo.usp_consultar_materias_estudiante_paginado"));
        verify(query).setParameter("idUsuario", USUARIO);
        verify(query).setParameter("busqueda", "ana");
        verify(query).setParameter("numeroPagina", 1);
        verify(query).setParameter("tamanoPagina", 15);
        assertEquals(16, pagina.totalRegistros());
        final var primera = pagina.materias().getFirst();
        assertEquals("Calculo", primera.nombreAsignatura());
        assertEquals("101", primera.codigoAsignatura());
        assertEquals("Ana Perez", primera.nombreDocente());
        assertTrue(primera.esMatriculaActiva());
        final var segunda = pagina.materias().get(1);
        assertNull(segunda.creditos());
        assertNull(segunda.nombreDocente());
        assertFalse(segunda.esMatriculaActiva());
    }

    @Test
    void materias_exige_usuario_y_valida_columnas() {
        assertThrows(CrosscuttingException.class, () -> estudiante.consultarMateriasEstudiantePaginadas(null, null, 1, 20));

        when(query.getResultList()).thenReturn(List.<Object>of((Object) new Object[]{GRUPO, "x"}));
        assertThrows(RuntimeException.class, () -> estudiante.consultarMateriasEstudiantePaginadas(USUARIO, null, 1, 20));
    }
}
