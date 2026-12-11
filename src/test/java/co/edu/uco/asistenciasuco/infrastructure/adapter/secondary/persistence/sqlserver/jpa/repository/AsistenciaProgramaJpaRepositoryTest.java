package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.SpAsistenciaSesionPaginadoEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.SpGrupoProgramaPaginadoEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.SpSesionGrupoPaginadoEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.UvHorarioEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error.DatabaseOperationException;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;
import java.time.LocalTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;

/** HU064/HU060/HU061: native EXEC de los SP paginados de lectura del coordinador. */
class AsistenciaProgramaJpaRepositoryTest {

    private static final UUID CORRELATION = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID EJECUTOR = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID PERIODO = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID GRUPO = UUID.fromString("55555555-5555-5555-5555-555555555555");
    private static final UUID SESION = UUID.fromString("66666666-6666-6666-6666-666666666666");

    private final EntityManager entityManager = mock(EntityManager.class);
    private final Query query = mock(Query.class);
    private final TypedQuery<UvHorarioEntity> horarios = mock(TypedQuery.class);
    private final co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterCatalogPort catalogo =
            mock(co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterCatalogPort.class);
    @SuppressWarnings("unchecked")
    private final org.springframework.beans.factory.ObjectProvider<co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterCatalogPort> parametros =
            mock(org.springframework.beans.factory.ObjectProvider.class);
    private AsistenciaProgramaJpaRepository repository;

    @BeforeEach
    void preparar() {
        CorrelationIdContext.set(CORRELATION);
        repository = new AsistenciaProgramaJpaRepository(entityManager, parametros);
        when(parametros.getObject()).thenReturn(catalogo);
        when(catalogo.getRequiredParameter("TIEMPO", "ZONA_HORARIA_IANA")).thenReturn("America/Bogota");
        when(entityManager.createNativeQuery(anyString(), any(Class.class))).thenReturn(query);
        when(query.setParameter(anyString(), any())).thenReturn(query);
        when(entityManager.createQuery(anyString(), eq(UvHorarioEntity.class))).thenReturn(horarios);
        when(horarios.setParameter(anyString(), any())).thenReturn(horarios);
        when(horarios.getResultList()).thenReturn(Collections.emptyList());
    }

    @AfterEach
    void limpiar() {
        CorrelationIdContext.clear();
    }

    @Test
    void constructor_rechaza_entity_manager_nulo() {
        assertThrows(NullPointerException.class, () -> new AsistenciaProgramaJpaRepository(null, parametros));
    }

    @Test
    void T_064_PAT_01_grupos_enlaza_filtros_y_mapea_total() {
        when(query.getResultList()).thenReturn(List.of(entidad(SpGrupoProgramaPaginadoEntity.class, Map.ofEntries(
                Map.entry("id", GRUPO), Map.entry("codigo", 3), Map.entry("nombre", "Grupo 3"),
                Map.entry("nombreAsignatura", "Calculo"), Map.entry("capacidadMaximaPermitida", 30),
                Map.entry("estudiantesActivos", 25), Map.entry("cuposDisponibles", 5),
                Map.entry("grupoEstaHablitado", true),
                Map.entry("fechaInicioPeriodoAcademico", LocalDate.of(2026, 1, 20)),
                Map.entry("totalRegistros", 14), Map.entry("idProgramaResponsable", PERIODO),
                Map.entry("nombreProgramaResponsable", "Sistemas"), Map.entry("esResponsable", true),
                Map.entry("idPeriodoAcademico", PERIODO), Map.entry("nombrePeriodoAcademico", "2026-2")))));

        final var pagina = repository.consultarGrupos(EJECUTOR, PERIODO, "calc", "OPT", 2, 5);

        verify(entityManager).createNativeQuery(contains("EXEC dbo.usp_consultar_grupos_paginado"),
                eq(SpGrupoProgramaPaginadoEntity.class));
        verify(query).setParameter("idUsuarioEjecutor", EJECUTOR);
        verify(query).setParameter("idCorrelacion", CORRELATION);
        verify(query).setParameter("idPeriodoAcademico", PERIODO);
        verify(query).setParameter("filtroTexto", "calc");
        // E2E H-33: el caracter viaja al SP, que filtra en la base
        verify(query).setParameter("codigoCaracter", "OPT");
        verify(query).setParameter("numeroPagina", 2);
        verify(query).setParameter("tamanoPagina", 5);
        assertEquals(14, pagina.total());
        final var grupo = pagina.elementos().getFirst();
        assertEquals(GRUPO, grupo.id());
        assertEquals("Calculo", grupo.nombreAsignatura());
        assertEquals(5, grupo.cuposDisponibles());
        assertTrue(grupo.habilitado());
        assertEquals(LocalDate.of(2026, 1, 20), grupo.inicioPeriodo());
        assertEquals(PERIODO, grupo.idProgramaResponsable());
        assertEquals("Sistemas", grupo.nombreProgramaResponsable());
        assertTrue(grupo.esResponsable());
        // E2E H-32: el periodo de cada grupo
        assertEquals(PERIODO, grupo.idPeriodoAcademico());
        assertEquals("2026-2", grupo.nombrePeriodoAcademico());
    }

    @Test
    void DEC077_grupo_sin_programa_responsable_mapea_es_responsable_falso() {
        when(query.getResultList()).thenReturn(List.of(
                entidad(SpGrupoProgramaPaginadoEntity.class, Map.of("id", GRUPO, "codigo", 1, "totalRegistros", 1))));

        final var grupo = repository.consultarGrupos(EJECUTOR, null, null, 1, 10).elementos().getFirst();

        assertNull(grupo.idProgramaResponsable());
        assertNull(grupo.nombreProgramaResponsable());
        assertFalse(grupo.esResponsable());
    }

    @Test
    void W2A_PAT_01_grupos_agrega_el_horario_ordenado_de_cada_grupo_de_la_pagina() {
        final UUID otro = UUID.fromString("77777777-7777-7777-7777-777777777777");
        when(query.getResultList()).thenReturn(List.of(
                entidad(SpGrupoProgramaPaginadoEntity.class, Map.of("id", GRUPO, "codigo", 1, "nombre", "G1", "totalRegistros", 2)),
                entidad(SpGrupoProgramaPaginadoEntity.class, Map.of("id", otro, "codigo", 2, "nombre", "G2", "totalRegistros", 2))));
        when(horarios.getResultList()).thenReturn(List.of(
                entidad(UvHorarioEntity.class, Map.of("idGrupo", GRUPO, "codigoDia", "MI", "nombreDia", "Miercoles",
                        "horaInicio", LocalTime.of(14, 0), "horaFin", LocalTime.of(16, 0))),
                entidad(UvHorarioEntity.class, Map.of("idGrupo", GRUPO, "codigoDia", "LU", "nombreDia", "Lunes",
                        "horaInicio", LocalTime.of(8, 0), "horaFin", LocalTime.of(10, 0)))));

        final var pagina = repository.consultarGrupos(EJECUTOR, null, null, 1, 10);

        assertEquals(2, pagina.total());
        assertEquals(List.of("LU", "MI"), pagina.elementos().getFirst().franjas().stream().map(f -> f.codigoDia()).toList());
        assertEquals("Lunes", pagina.elementos().getFirst().franjas().getFirst().nombreDia());
        assertTrue(pagina.elementos().get(1).franjas().isEmpty(), "un grupo sin horario trae lista vacia");
        verify(horarios).setParameter("idsGrupo", List.of(GRUPO, otro));
    }

    @Test
    void W2A_PAT_02_sin_grupos_no_consulta_el_horario() {
        when(query.getResultList()).thenReturn(Collections.emptyList());

        repository.consultarGrupos(EJECUTOR, null, null, 1, 10);

        verify(entityManager, never()).createQuery(anyString(), eq(UvHorarioEntity.class));
    }

    @Test
    void T_064_PAT_02_sin_filas_el_total_es_cero() {
        when(query.getResultList()).thenReturn(Collections.emptyList());

        final var pagina = repository.consultarGrupos(EJECUTOR, null, null, 1, 10);

        assertEquals(0, pagina.total());
        assertTrue(pagina.elementos().isEmpty());
    }

    @Test
    void T_060_PAT_01_sesiones_enlaza_grupo_y_rango() {
        final LocalDate desde = LocalDate.of(2026, 2, 1);
        final LocalDate hasta = LocalDate.of(2026, 2, 28);
        when(query.getResultList()).thenReturn(List.of(entidad(SpSesionGrupoPaginadoEntity.class, Map.of(
                "id", SESION, "idGrupo", GRUPO, "codigo", "S-01", "numeroSemana", 2,
                "fechaHoraInicio", LocalDateTime.of(2026, 2, 3, 7, 0)))));

        final var pagina = repository.consultarSesionesGrupo(EJECUTOR, GRUPO, desde, hasta, 1, 10);

        verify(entityManager).createNativeQuery(contains("EXEC dbo.usp_consultar_sesiones_grupo_paginado"),
                eq(SpSesionGrupoPaginadoEntity.class));
        verify(query).setParameter("idGrupo", GRUPO);
        // E2E P2 F-03: el dia del filtro es el de Bogota (UTC-5): desde = 00:00 local del 1/2 y hasta (inclusivo) = 23:59:59.9999999 local del 28/2
        verify(query).setParameter("fechaDesde", LocalDateTime.of(2026, 2, 1, 5, 0));
        verify(query).setParameter("fechaHasta", LocalDateTime.of(2026, 3, 1, 4, 59, 59, 999_999_900));
        assertEquals(0, pagina.total());
        assertEquals("S-01", pagina.elementos().getFirst().codigo());
        assertEquals(2, pagina.elementos().getFirst().numeroSemana());
    }

    @Test
    void F03_el_filtro_de_fechas_usa_el_dia_de_bogota_con_hasta_inclusivo_y_admite_nulos() {
        final java.time.ZoneId ZONA = java.time.ZoneId.of("America/Bogota");
        assertEquals(LocalDateTime.of(2026, 12, 11, 5, 0), AsistenciaProgramaJpaRepository.inicioDiaUtc(LocalDate.of(2026, 12, 11), ZONA));
        assertEquals(LocalDateTime.of(2026, 12, 12, 4, 59, 59, 999_999_900), AsistenciaProgramaJpaRepository.finDiaUtc(LocalDate.of(2026, 12, 11), ZONA));
        assertEquals(null, AsistenciaProgramaJpaRepository.inicioDiaUtc(null, ZONA));
        assertEquals(null, AsistenciaProgramaJpaRepository.finDiaUtc(null, ZONA));
        assertEquals(LocalDateTime.of(2026, 12, 11, 0, 0), AsistenciaProgramaJpaRepository.inicioDiaUtc(LocalDate.of(2026, 12, 11), java.time.ZoneOffset.UTC));
    }

    @Test
    void T_061_PAT_01_asistencias_enlaza_sesion_y_filtro_y_mapea_estudiante() {
        when(query.getResultList()).thenReturn(List.of(
                entidad(SpAsistenciaSesionPaginadoEntity.class, Map.of(
                        "idDetalleAsistencia", UUID.randomUUID(), "idSesion", SESION, "numeroIdentificacion", "1017000111",
                        "nombreCompleto", "Ana Ruiz", "asistio", true, "totalRegistros", 2)),
                entidad(SpAsistenciaSesionPaginadoEntity.class, Map.of(
                        "idDetalleAsistencia", UUID.randomUUID(), "idSesion", SESION, "codigoRazonCausa", "INJ",
                        "totalRegistros", 2))));

        final var pagina = repository.consultarAsistenciasSesion(EJECUTOR, SESION, true, 1, 10);

        verify(entityManager).createNativeQuery(contains("EXEC dbo.usp_consultar_asistencias_sesion_paginado"),
                eq(SpAsistenciaSesionPaginadoEntity.class));
        verify(query).setParameter("idSesion", SESION);
        verify(query).setParameter("asistio", true);
        assertEquals(2, pagina.total());
        assertEquals("1017000111", pagina.elementos().getFirst().numeroIdentificacion());
        assertTrue(pagina.elementos().getFirst().asistio());
        assertNull(pagina.elementos().get(1).numeroIdentificacion());
        assertFalse(pagina.elementos().get(1).asistio());
        assertEquals("INJ", pagina.elementos().get(1).codigoRazonCausa());
    }

    @Test
    void PAG_001_del_sp_se_traduce_a_validacion() {
        when(query.getResultList()).thenThrow(new PersistenceException("wrap",
                new RuntimeException("DBCODE=PAG_001|Paginacion invalida")));

        assertThrows(ValidationException.class, () -> repository.consultarGrupos(EJECUTOR, null, null, 1, 10));
    }

    @Test
    void fallo_tecnico_se_traduce_a_error_de_operacion() {
        when(query.getResultList()).thenThrow(new PersistenceException("timeout"));

        assertThrows(DatabaseOperationException.class,
                () -> repository.consultarAsistenciasSesion(EJECUTOR, SESION, null, 1, 10));
    }

    private static <T> T entidad(final Class<T> tipo, final Map<String, Object> campos) {
        try {
            final var constructor = tipo.getDeclaredConstructor();
            constructor.setAccessible(true);
            final T instancia = constructor.newInstance();
            campos.forEach((campo, valor) -> ReflectionTestUtils.setField(instancia, campo, valor));
            return instancia;
        } catch (final ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
