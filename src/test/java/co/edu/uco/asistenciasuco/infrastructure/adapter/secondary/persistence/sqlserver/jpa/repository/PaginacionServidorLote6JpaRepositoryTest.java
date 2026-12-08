package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.features.asistencia.common.PaginaResultado;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.AsistenciaTomaFiltradaFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.AsistenciasTomaFiltradas;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.ConteosToma;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.RegistroSesionFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.ResumenTomasSesionFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.ResumenTomasSesionPaginadaFila;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.TomaAsistenciaRepositoryPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.procedure.JpaProcedureExecutor;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.procedure.ProcedureRow;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.Query;
import jakarta.persistence.Tuple;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository.TomaAsistenciaJpaRepositoryTest.tupla;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** PAG-SERVIDOR lote 6: adaptador JPA de la toma filtrada, la accion masiva, el resumen paginado y el detalle de la sesion. */
class PaginacionServidorLote6JpaRepositoryTest {

    private static final UUID SESION = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID GRUPO = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID TOMA = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID USUARIO = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID ESTUDIANTE = UUID.fromString("55555555-5555-5555-5555-555555555555");

    private final EntityManager entityManager = mock(EntityManager.class);
    private final JpaProcedureExecutor executor = mock(JpaProcedureExecutor.class);
    private final Query query = mock(Query.class);
    private final TomaAsistenciaJpaRepository repository = new TomaAsistenciaJpaRepository(entityManager, executor);
    private UUID correlacion;

    @BeforeEach
    void preparar() {
        correlacion = UUID.randomUUID();
        CorrelationIdContext.set(correlacion);
        when(entityManager.createNativeQuery(anyString(), eq(Tuple.class))).thenReturn(query);
        when(query.setParameter(anyString(), any())).thenReturn(query);
    }

    @AfterEach
    void limpiar() {
        CorrelationIdContext.clear();
    }

    private static Map<String, Object> conteos(final Map<String, Object> fila) {
        fila.put("totalEstudiantes", 30);
        fila.put("totalPresentes", 20);
        fila.put("totalAusentes", 5);
        fila.put("totalExcusas", 2);
        fila.put("totalSinRegistro", 3);
        fila.put("totalMarcadosAlCerrar", 1);
        return fila;
    }

    @Test
    void toma_filtrada_envia_filtros_lee_las_filas_y_los_conteos() {
        final Map<String, Object> fila = new HashMap<>();
        fila.put("idEstudiante", ESTUDIANTE.toString());
        fila.put("nombreCompletoEstudiante", "Ana Perez");
        fila.put("codigoRazonCausa", "SJC");
        fila.put("registradoPorEstudiante", false);
        fila.put("fechaRegistroUtc", Timestamp.valueOf("2026-12-07 13:05:00"));
        fila.put("esFaltante", true);
        fila.put("fueMarcadoAlCerrar", 1);
        fila.put("totalRegistros", 8);
        when(query.getResultList()).thenReturn(List.of(tupla(conteos(fila))));

        final AsistenciasTomaFiltradas resultado = repository.consultarAsistenciasFiltradas(TOMA, "POR_VALIDAR", "ana", 2, 5, USUARIO);

        assertEquals(new AsistenciaTomaFiltradaFila(ESTUDIANTE, "Ana Perez", "SJC", false, Instant.parse("2026-12-07T13:05:00Z"), true, true),
                resultado.pagina().elementos().getFirst());
        assertEquals(8, resultado.pagina().totalElementos());
        assertEquals(2, resultado.pagina().numeroPagina());
        assertEquals(new ConteosToma(30, 20, 5, 2, 3, 1), resultado.conteos());
        verify(entityManager).createNativeQuery(TomaAsistenciaJpaRepository.SQL_ASISTENCIAS_FILTRADAS, Tuple.class);
        verify(query).setParameter("filtroEstado", "POR_VALIDAR");
        verify(query).setParameter("busqueda", "ana");
        verify(query).setParameter("idToma", TOMA);
        verify(query).setParameter("tamanoPagina", 5);
    }

    @Test
    void toma_filtrada_sin_filas_lee_los_conteos_de_la_fila_sin_estudiante_o_usa_ceros() {
        final Map<String, Object> vacia = new HashMap<>();
        vacia.put("idEstudiante", null);
        vacia.put("totalRegistros", 0);
        when(query.getResultList()).thenReturn(List.of(tupla(conteos(vacia))));

        final AsistenciasTomaFiltradas resultado = repository.consultarAsistenciasFiltradas(TOMA, null, null, 1, 50, USUARIO);
        assertTrue(resultado.pagina().elementos().isEmpty());
        assertEquals(0, resultado.pagina().totalElementos());
        assertEquals(30, resultado.conteos().totalEstudiantes());

        when(query.getResultList()).thenReturn(List.of());
        assertEquals(ConteosToma.VACIOS, repository.consultarAsistenciasFiltradas(TOMA, null, null, 1, 50, USUARIO).conteos());

        when(query.getResultList()).thenThrow(new PersistenceException("DBCODE=SEC_002|ajena"));
        assertThrows(ForbiddenException.class, () -> repository.consultarAsistenciasFiltradas(TOMA, null, null, 1, 50, USUARIO));
    }

    @Test
    @SuppressWarnings("unchecked")
    void accion_masiva_envia_la_accion_y_lee_las_cuatro_columnas() {
        when(executor.executeWithExtras(eq("marcarAsistenciasTomaMasivo"), eq(TomaAsistenciaJpaRepository.SQL_MARCAR_MASIVO), anyMap(),
                eq(correlacion), eq(4))).thenReturn(new ProcedureRow(null, Arrays.asList(TOMA.toString(), SESION.toString(), GRUPO.toString(), 6)));

        final TomaAsistenciaRepositoryPort.LoteRegistrado lote = repository.marcarMasivo(TOMA, "PRESENTES", USUARIO);

        assertEquals(new TomaAsistenciaRepositoryPort.LoteRegistrado(TOMA, SESION, GRUPO, 6), lote);
        final ArgumentCaptor<Map<String, Object>> parametros = ArgumentCaptor.forClass(Map.class);
        verify(executor).executeWithExtras(eq("marcarAsistenciasTomaMasivo"), eq(TomaAsistenciaJpaRepository.SQL_MARCAR_MASIVO),
                parametros.capture(), eq(correlacion), eq(4));
        assertEquals(Map.of("idToma", TOMA, "accion", "PRESENTES", "idCorrelacion", correlacion, "idUsuarioEjecutor", USUARIO),
                parametros.getValue());
    }

    @Test
    void resumen_paginado_lee_el_resumen_y_el_json_de_estados_por_toma() {
        final UUID toma2 = UUID.randomUUID();
        final Map<String, Object> fila = new HashMap<>();
        fila.put("idEstudiante", ESTUDIANTE.toString());
        fila.put("nombreCompletoEstudiante", "Ana Perez");
        fila.put("minutosSesion", 120);
        fila.put("minutosAsistidos", 60);
        fila.put("minutosFalta", 60);
        fila.put("minutosExcusa", 0);
        fila.put("minutosSinRegistro", 0);
        fila.put("codigoEstadoSesionEstudiante", "PARCIAL");
        fila.put("tomasAusentes", 1);
        fila.put("estadosTomasJson", "[{\"idToma\":\"" + TOMA + "\",\"codigo\":\"AN\"},{\"idToma\":\"" + toma2 + "\",\"codigo\":null}]");
        fila.put("totalRegistros", 31);
        final Map<String, Object> sinTomas = new HashMap<>(fila);
        sinTomas.put("estadosTomasJson", null);
        when(query.getResultList()).thenReturn(List.of(tupla(fila), tupla(sinTomas)));

        final PaginaResultado<ResumenTomasSesionPaginadaFila> pagina = repository.consultarResumenTomasSesionPaginado(SESION, "ana", 1, 10, USUARIO);

        assertEquals(31, pagina.totalElementos());
        assertEquals(new ResumenTomasSesionFila(ESTUDIANTE, "Ana Perez", 120, 60, 60, 0, 0, "PARCIAL", 1), pagina.elementos().getFirst().resumen());
        assertEquals(List.of(new ResumenTomasSesionPaginadaFila.EstadoEnToma(TOMA, "AN"), new ResumenTomasSesionPaginadaFila.EstadoEnToma(toma2, null)),
                pagina.elementos().getFirst().estadosTomas());
        assertTrue(pagina.elementos().get(1).estadosTomas().isEmpty());
        verify(entityManager).createNativeQuery(TomaAsistenciaJpaRepository.SQL_RESUMEN_TOMAS_SESION_PAGINADO, Tuple.class);
        verify(query).setParameter("idSesion", SESION);
        verify(query).setParameter("busqueda", "ana");
        assertTrue(TomaAsistenciaJpaRepository.estadosTomas(" ").isEmpty());
    }

    @Test
    void detalle_de_la_sesion_lee_documento_y_ultimo_estado() {
        final Map<String, Object> fila = new HashMap<>();
        fila.put("idEstudiante", ESTUDIANTE.toString());
        fila.put("documento", "1020304050");
        fila.put("nombreCompleto", "Ana Perez");
        fila.put("codigoRazonCausa", null);
        fila.put("totalRegistros", 1);
        when(query.getResultList()).thenReturn(List.of(tupla(fila)));

        final PaginaResultado<RegistroSesionFila> pagina = repository.consultarRegistrosSesion(SESION, null, 1, 15, USUARIO);

        assertEquals(new RegistroSesionFila(ESTUDIANTE, "1020304050", "Ana Perez", null), pagina.elementos().getFirst());
        assertEquals(1, pagina.totalElementos());
        verify(entityManager).createNativeQuery(TomaAsistenciaJpaRepository.SQL_REGISTROS_SESION, Tuple.class);

        when(query.getResultList()).thenThrow(new PersistenceException("DBCODE=SEC_002|ajena"));
        assertThrows(ForbiddenException.class, () -> repository.consultarRegistrosSesion(SESION, null, 1, 15, USUARIO));
        assertThrows(ForbiddenException.class, () -> repository.consultarResumenTomasSesionPaginado(SESION, null, 1, 15, USUARIO));
    }
}
