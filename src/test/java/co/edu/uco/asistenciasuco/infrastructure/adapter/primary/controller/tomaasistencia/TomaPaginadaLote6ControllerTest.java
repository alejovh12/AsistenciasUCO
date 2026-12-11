package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.tomaasistencia;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.features.asistencia.common.PaginaResultado;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.abrirtoma.primaryports.AbrirTomaAsistenciaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.cerrartoma.primaryports.CerrarTomaAsistenciaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.AsistenciaTomaFiltradaFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.AsistenciasTomaFiltradas;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.ConteosToma;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.RegistroSesionFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.ResumenTomasSesionFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.ResumenTomasSesionPaginadaFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarasistenciastoma.primaryports.ConsultarAsistenciasTomaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarasistenciastomafiltradas.primaryports.ConsultarAsistenciasTomaFiltradasInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarfaltantestoma.primaryports.ConsultarFaltantesTomaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarregistrossesion.primaryports.ConsultarRegistrosSesionInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarresumensesion.primaryports.ConsultarResumenTomasSesionInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarresumensesionpaginado.primaryports.ConsultarResumenTomasSesionPaginadoInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultartomassesion.primaryports.ConsultarTomasSesionInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.marcarasistenciastomamasivo.primaryports.MarcarAsistenciasTomaMasivoInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.registrarasistenciastoma.primaryports.RegistrarAsistenciasTomaInputPort;
import co.edu.uco.asistenciasuco.crosscutting.exception.catalog.CommonErrorCode;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.error.GlobalExceptionHandler;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.contract.AuthenticatedUserResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** PAG-SERVIDOR lote 6: contrato HTTP de la toma filtrada, la accion masiva, el resumen paginado y el detalle de la sesion. */
class TomaPaginadaLote6ControllerTest {

    private static final UUID ACTOR = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SESION = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID TOMA = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID ESTUDIANTE = UUID.fromString("55555555-5555-5555-5555-555555555555");

    private ConsultarAsistenciasTomaFiltradasInputPort filtradas;
    private MarcarAsistenciasTomaMasivoInputPort masivo;
    private ConsultarResumenTomasSesionPaginadoInputPort resumen;
    private ConsultarRegistrosSesionInputPort registros;
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        filtradas = mock(ConsultarAsistenciasTomaFiltradasInputPort.class);
        masivo = mock(MarcarAsistenciasTomaMasivoInputPort.class);
        resumen = mock(ConsultarResumenTomasSesionPaginadoInputPort.class);
        registros = mock(ConsultarRegistrosSesionInputPort.class);
        final AuthenticatedUserResolver usuario = () -> ACTOR;
        mvc = MockMvcBuilders.standaloneSetup(
                        new TomaAsistenciaController(mock(CerrarTomaAsistenciaInputPort.class), mock(RegistrarAsistenciasTomaInputPort.class),
                                mock(ConsultarAsistenciasTomaInputPort.class), mock(ConsultarFaltantesTomaInputPort.class), filtradas, masivo, usuario),
                        new SesionTomaController(mock(AbrirTomaAsistenciaInputPort.class), mock(ConsultarTomasSesionInputPort.class),
                                mock(ConsultarResumenTomasSesionInputPort.class), resumen, usuario),
                        new SesionRegistrosController(registros, usuario))
                .setControllerAdvice(new GlobalExceptionHandler(codigo -> Optional.empty()))
                .build();
    }

    @Test
    void toma_filtrada_responde_la_pagina_y_los_conteos_de_toda_la_toma() throws Exception {
        when(filtradas.execute(new ConsultarAsistenciasTomaFiltradasInputPort.Consulta(TOMA, "POR_VALIDAR", "ana", 2, 15, ACTOR)))
                .thenReturn(new AsistenciasTomaFiltradas(new PaginaResultado<>(List.of(new AsistenciaTomaFiltradaFila(ESTUDIANTE, "Ana Perez",
                        "SJC", false, Instant.parse("2026-12-07T13:05:00Z"), true, true)), 2, 15, 16), new ConteosToma(30, 20, 5, 2, 3, 4)));

        mvc.perform(get("/api/v1/tomas/{t}/asistencias/filtradas", TOMA)
                        .param("estado", "POR_VALIDAR").param("busqueda", "ana").param("pagina", "2").param("tamano", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exitoso").value(true))
                .andExpect(jsonPath("$.numeroPagina").value(2))
                .andExpect(jsonPath("$.tamanoPagina").value(15))
                .andExpect(jsonPath("$.totalElementos").value(16))
                .andExpect(jsonPath("$.totalPaginas").value(2))
                .andExpect(jsonPath("$.elementos[0].estudianteId").value(ESTUDIANTE.toString()))
                .andExpect(jsonPath("$.elementos[0].estado").value("SJC"))
                .andExpect(jsonPath("$.elementos[0].fechaRegistroUtc").value("2026-12-07T13:05:00Z"))
                .andExpect(jsonPath("$.elementos[0].esFaltante").value(true))
                .andExpect(jsonPath("$.elementos[0].fueMarcadoAlCerrar").value(true))
                .andExpect(jsonPath("$.conteos.totalEstudiantes").value(30))
                .andExpect(jsonPath("$.conteos.totalPresentes").value(20))
                .andExpect(jsonPath("$.conteos.totalAusentes").value(5))
                .andExpect(jsonPath("$.conteos.totalExcusas").value(2))
                .andExpect(jsonPath("$.conteos.totalSinRegistro").value(3))
                .andExpect(jsonPath("$.conteos.totalMarcadosAlCerrar").value(4));
    }

    @Test
    void toma_filtrada_sin_filas_conserva_los_conteos_y_un_filtro_invalido_es_400() throws Exception {
        when(filtradas.execute(new ConsultarAsistenciasTomaFiltradasInputPort.Consulta(TOMA, null, null, null, null, ACTOR)))
                .thenReturn(new AsistenciasTomaFiltradas(new PaginaResultado<>(List.of(), 1, 50, 0), new ConteosToma(3, 1, 1, 1, 0, 0)));
        mvc.perform(get("/api/v1/tomas/{t}/asistencias/filtradas", TOMA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos").isEmpty())
                .andExpect(jsonPath("$.totalPaginas").value(0))
                .andExpect(jsonPath("$.conteos.totalEstudiantes").value(3));

        when(filtradas.execute(new ConsultarAsistenciasTomaFiltradasInputPort.Consulta(TOMA, "OTRO", null, null, null, ACTOR)))
                .thenThrow(new ValidationException(CommonErrorCode.VALIDATION_ERROR.code(), "El estado debe ser TODOS, AN, SJC, EX, SIN o POR_VALIDAR."));
        mvc.perform(get("/api/v1/tomas/{t}/asistencias/filtradas", TOMA).param("estado", "OTRO"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void accion_masiva_responde_los_estudiantes_cambiados_y_exige_la_accion() throws Exception {
        when(masivo.execute(new MarcarAsistenciasTomaMasivoInputPort.Comando(TOMA, "PRESENTES", ACTOR)))
                .thenReturn(new MarcarAsistenciasTomaMasivoInputPort.Resultado(TOMA, SESION, 12));

        mvc.perform(post("/api/v1/tomas/{t}/asistencias/masivas", TOMA).contentType(MediaType.APPLICATION_JSON).content("{\"accion\":\"PRESENTES\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exitoso").value(true))
                .andExpect(jsonPath("$.datos.idToma").value(TOMA.toString()))
                .andExpect(jsonPath("$.datos.idSesion").value(SESION.toString()))
                .andExpect(jsonPath("$.datos.totalRegistros").value(12));

        mvc.perform(post("/api/v1/tomas/{t}/asistencias/masivas", TOMA).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        verify(masivo, never()).execute(new MarcarAsistenciasTomaMasivoInputPort.Comando(TOMA, null, ACTOR));
    }

    @Test
    void resumen_paginado_trae_el_estado_en_cada_toma() throws Exception {
        final UUID toma2 = UUID.randomUUID();
        when(resumen.execute(new ConsultarResumenTomasSesionPaginadoInputPort.Consulta(SESION, "ana", 1, 10, ACTOR)))
                .thenReturn(new PaginaResultado<>(List.of(new ResumenTomasSesionPaginadaFila(
                        new ResumenTomasSesionFila(ESTUDIANTE, "Ana Perez", 120, 60, 60, 0, 0, "PARCIAL", 1),
                        List.of(new ResumenTomasSesionPaginadaFila.EstadoEnToma(TOMA, "AN"),
                                new ResumenTomasSesionPaginadaFila.EstadoEnToma(toma2, null)))), 1, 10, 31));

        mvc.perform(get("/api/v1/sesiones/{s}/tomas/resumen/paginado", SESION).param("busqueda", "ana").param("pagina", "1").param("tamano", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(31))
                .andExpect(jsonPath("$.totalPaginas").value(4))
                .andExpect(jsonPath("$.elementos[0].estudianteId").value(ESTUDIANTE.toString()))
                .andExpect(jsonPath("$.elementos[0].minutosAsistidos").value(60))
                .andExpect(jsonPath("$.elementos[0].estado").value("PARCIAL"))
                .andExpect(jsonPath("$.elementos[0].tomasAusentes").value(1))
                .andExpect(jsonPath("$.elementos[0].tomas[0].tomaId").value(TOMA.toString()))
                .andExpect(jsonPath("$.elementos[0].tomas[0].estado").value("AN"))
                .andExpect(jsonPath("$.elementos[0].tomas[1].estado").isEmpty());
    }

    @Test
    void detalle_de_la_sesion_paginado_y_rechazo_de_ambito() throws Exception {
        when(registros.execute(new ConsultarRegistrosSesionInputPort.Consulta(SESION, "1020", 1, 15, ACTOR)))
                .thenReturn(new PaginaResultado<>(List.of(new RegistroSesionFila(ESTUDIANTE, "1020304050", "Ana Perez", null)), 1, 15, 1));

        mvc.perform(get("/api/v1/sesiones/{s}/registros/paginados", SESION).param("busqueda", "1020").param("pagina", "1").param("tamano", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.elementos[0].documento").value("1020304050"))
                .andExpect(jsonPath("$.elementos[0].nombreCompleto").value("Ana Perez"))
                .andExpect(jsonPath("$.elementos[0].estado").isEmpty());

        when(registros.execute(any())).thenThrow(new ForbiddenException("No es titular."));
        mvc.perform(get("/api/v1/sesiones/{s}/registros/paginados", SESION))
                .andExpect(status().isForbidden());
    }

    /** E2E F6: pagina=0 en las cinco rutas paginadas de la toma y la sesion es 400 PAG_001 (antes VALIDATION_ERROR) y no llega al caso de uso. */
    @Test
    void pagina_cero_responde_400_pag_001_en_las_rutas_paginadas() throws Exception {
        for (final String ruta : new String[]{"/api/v1/tomas/" + TOMA + "/asistencias/filtradas", "/api/v1/tomas/" + TOMA + "/asistencias",
                "/api/v1/tomas/" + TOMA + "/faltantes", "/api/v1/sesiones/" + SESION + "/tomas/resumen/paginado",
                "/api/v1/sesiones/" + SESION + "/registros/paginados"}) {
            mvc.perform(get(ruta).param("pagina", "0"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("PAG_001"));
        }
        verify(filtradas, never()).execute(any());
        verify(registros, never()).execute(any());
    }

    /** E2E F1: una pagina que desborda el desplazamiento tambien es PAG_001. */
    @Test
    void pagina_que_desborda_el_desplazamiento_responde_400_pag_001() throws Exception {
        mvc.perform(get("/api/v1/tomas/{t}/asistencias/filtradas", TOMA).param("pagina", "2147483647").param("tamano", "100"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PAG_001"));
    }
}
