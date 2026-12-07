package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.admin;

import co.edu.uco.asistenciasuco.application.features.admin.consultarcomparativafacultades.primaryports.ConsultarComparativaFacultadesInputPort;
import co.edu.uco.asistenciasuco.application.features.admin.consultarcomparativafacultades.primaryports.dto.ComparativaFacultadDTO;
import co.edu.uco.asistenciasuco.application.features.admin.consultarcomparativafacultades.primaryports.dto.ConsultarComparativaFacultadesDTO;
import co.edu.uco.asistenciasuco.application.features.admin.consultarcomparativafacultades.primaryports.interactor.ConsultarComparativaFacultadesPaginadaInteractor;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.ConsultarComparativaProgramasInputPort;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.dto.ComparativaProgramaDTO;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.dto.ConsultarComparativaProgramasDTO;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.interactor.ConsultarComparativaProgramasPaginadaInteractor;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.decano.DecanoComparativaPaginadaController;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.error.GlobalExceptionHandler;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.contract.AuthenticatedUserResolver;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * PAG-SERVIDOR lote 5: {@code GET /api/v1/decano/comparativa-programas/paginada} y {@code /admin/comparativa-facultades/paginada}
 * cortan la pagina sobre el puerto de la comparativa completa (el que decora la cache), con el mismo orden.
 */
class ComparativasPaginadasLote5ControllerTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID PERIODO = UUID.randomUUID();

    private final ConsultarComparativaProgramasInputPort programas = mock(ConsultarComparativaProgramasInputPort.class);
    private final ConsultarComparativaFacultadesInputPort facultades = mock(ConsultarComparativaFacultadesInputPort.class);
    private final AuthenticatedUserResolver identity = () -> ACTOR;
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
                    new DecanoComparativaPaginadaController(new ConsultarComparativaProgramasPaginadaInteractor(programas), identity),
                    new AdminComparativaPaginadaController(new ConsultarComparativaFacultadesPaginadaInteractor(facultades), identity))
            .setControllerAdvice(new GlobalExceptionHandler(codigo -> java.util.Optional.empty())).build();

    private static ComparativaProgramaDTO programa(final int n) {
        return new ComparativaProgramaDTO(UUID.randomUUID(), "Programa " + n, true, 10, 1, 0, BigDecimal.TEN, 4, 2,
                BigDecimal.valueOf(n), BigDecimal.ONE, BigDecimal.ONE, BigDecimal.TEN, 0);
    }

    private static ComparativaFacultadDTO facultad(final int n) {
        return new ComparativaFacultadDTO(UUID.randomUUID(), "Facultad " + n, true, 3, 30, 2, 1, BigDecimal.TEN, 8, 4,
                BigDecimal.valueOf(n), BigDecimal.ONE, BigDecimal.ONE);
    }

    @Test
    void programas_devuelve_la_pagina_pedida_en_el_mismo_orden_y_el_total() throws Exception {
        when(programas.execute(new ConsultarComparativaProgramasDTO(ACTOR, PERIODO)))
                .thenReturn(IntStream.rangeClosed(1, 12).mapToObj(ComparativasPaginadasLote5ControllerTest::programa).toList());

        mvc.perform(get("/api/v1/decano/comparativa-programas/paginada").param("idPeriodoAcademico", PERIODO.toString())
                        .param("pagina", "2").param("tamano", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos.length()").value(5))
                .andExpect(jsonPath("$.elementos[0].nombrePrograma").value("Programa 6"))
                .andExpect(jsonPath("$.numeroPagina").value(2))
                .andExpect(jsonPath("$.tamanoPagina").value(5))
                .andExpect(jsonPath("$.totalElementos").value(12))
                .andExpect(jsonPath("$.totalPaginas").value(3));
    }

    @Test
    void programas_ultima_pagina_incompleta_y_pagina_fuera_de_rango_vacia() throws Exception {
        when(programas.execute(any())).thenReturn(IntStream.rangeClosed(1, 12).mapToObj(ComparativasPaginadasLote5ControllerTest::programa).toList());

        mvc.perform(get("/api/v1/decano/comparativa-programas/paginada").param("pagina", "3").param("tamano", "5"))
                .andExpect(jsonPath("$.elementos.length()").value(2));
        mvc.perform(get("/api/v1/decano/comparativa-programas/paginada").param("pagina", "9").param("tamano", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos.length()").value(0))
                .andExpect(jsonPath("$.totalElementos").value(12));
    }

    @Test
    void facultades_sin_parametros_usa_la_pagina_por_defecto_y_sin_periodo() throws Exception {
        when(facultades.execute(new ConsultarComparativaFacultadesDTO(ACTOR, null)))
                .thenReturn(List.of(facultad(1), facultad(2)));

        mvc.perform(get("/api/v1/admin/comparativa-facultades/paginada"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos[1].nombreFacultad").value("Facultad 2"))
                .andExpect(jsonPath("$.numeroPagina").value(1))
                .andExpect(jsonPath("$.totalElementos").value(2));
    }

    @Test
    void facultades_comparativa_nula_es_pagina_vacia() throws Exception {
        when(facultades.execute(any())).thenReturn(null);

        mvc.perform(get("/api/v1/admin/comparativa-facultades/paginada").param("pagina", "1").param("tamano", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos.length()").value(0))
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void pagina_o_tamano_invalidos_son_400_sin_consultar() throws Exception {
        mvc.perform(get("/api/v1/decano/comparativa-programas/paginada").param("pagina", "0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/admin/comparativa-facultades/paginada").param("tamano", "101")).andExpect(status().isBadRequest());
        verify(programas, never()).execute(any());
        verify(facultades, never()).execute(any());
    }
}
