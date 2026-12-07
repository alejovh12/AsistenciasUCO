package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.admin;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.admin.consultarhistorialcierres.primaryports.dto.CierrePeriodoReporteDTO;
import co.edu.uco.asistenciasuco.application.features.admin.consultarhistorialcierrespaginado.primaryports.ConsultarHistorialCierresPaginadoInputPort;
import co.edu.uco.asistenciasuco.application.features.coordinador.consultarperiodosacademicos.primaryports.dto.PeriodoAcademicoDTO;
import co.edu.uco.asistenciasuco.application.features.coordinador.consultarperiodosacademicospaginados.primaryports.ConsultarPeriodosAcademicosPaginadosInputPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.coordinador.PeriodosAcademicosPaginadosController;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.error.GlobalExceptionHandler;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.contract.AuthenticatedUserResolver;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** PAG-SERVIDOR lote 4: {@code GET /api/v1/coordinador/periodos-academicos/paginados} y {@code /admin/cierre-masivo/historial/paginado}. */
class ListadosPaginadosLote4ControllerTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID ID = UUID.randomUUID();

    private final ConsultarPeriodosAcademicosPaginadosInputPort periodos = mock(ConsultarPeriodosAcademicosPaginadosInputPort.class);
    private final ConsultarHistorialCierresPaginadoInputPort historial = mock(ConsultarHistorialCierresPaginadoInputPort.class);
    private final AuthenticatedUserResolver identity = () -> ACTOR;
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new PeriodosAcademicosPaginadosController(periodos, identity),
                    new AdminCierreMasivoHistorialController(historial, identity))
            .setControllerAdvice(new GlobalExceptionHandler(codigo -> java.util.Optional.empty())).build();

    @Test
    void periodos_devuelve_la_pagina_con_el_total_real() throws Exception {
        when(periodos.execute(new ConsultarPeriodosAcademicosPaginadosInputPort.Comando(ACTOR, "2027", "ACTIVO", 2, 5))).thenReturn(
                new ConsultarPeriodosAcademicosPaginadosInputPort.Resultado(List.of(new PeriodoAcademicoDTO(ID, UUID.randomUUID(), "UCO",
                        "2027-1", "20271", LocalDate.of(2027, 1, 20), LocalDate.of(2027, 6, 10), 2027, "ACTIVO")), 2, 5, 11));

        mvc.perform(get("/api/v1/coordinador/periodos-academicos/paginados").param("busqueda", "2027").param("estado", "ACTIVO")
                        .param("pagina", "2").param("tamano", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos[0].nombre").value("2027-1"))
                .andExpect(jsonPath("$.elementos[0].estado").value("ACTIVO"))
                .andExpect(jsonPath("$.numeroPagina").value(2))
                .andExpect(jsonPath("$.totalElementos").value(11))
                .andExpect(jsonPath("$.totalPaginas").value(3));
    }

    @Test
    void historial_sin_parametros_usa_la_pagina_por_defecto() throws Exception {
        when(historial.execute(new ConsultarHistorialCierresPaginadoInputPort.Comando(ACTOR, 1, 10))).thenReturn(
                new ConsultarHistorialCierresPaginadoInputPort.Resultado(List.of(new CierrePeriodoReporteDTO(ID, "2026-2",
                        OffsetDateTime.parse("2026-12-01T15:00:00Z"), 10, 4, 7, 3, "COMPLETADO", "admin-1")), 1, 10, 1));

        mvc.perform(get("/api/v1/admin/cierre-masivo/historial/paginado"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos[0].periodoCodigo").value("2026-2"))
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    void pagina_o_tamano_invalidos_y_busqueda_larga_son_400_sin_consultar() throws Exception {
        mvc.perform(get("/api/v1/coordinador/periodos-academicos/paginados").param("pagina", "0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/coordinador/periodos-academicos/paginados").param("busqueda", "x".repeat(101)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/admin/cierre-masivo/historial/paginado").param("tamano", "101")).andExpect(status().isBadRequest());
        verify(periodos, never()).execute(any());
        verify(historial, never()).execute(any());
    }

    @Test
    void sin_el_perfil_es_403() throws Exception {
        when(historial.execute(any())).thenThrow(new ForbiddenException(MensajeUsuarioErrorCode.ACC_APP_001));

        mvc.perform(get("/api/v1/admin/cierre-masivo/historial/paginado")).andExpect(status().isForbidden());
    }

    @Test
    void los_constructores_exigen_sus_dependencias() {
        assertThrows(NullPointerException.class, () -> new PeriodosAcademicosPaginadosController(null, identity));
        assertThrows(NullPointerException.class, () -> new PeriodosAcademicosPaginadosController(periodos, null));
        assertThrows(NullPointerException.class, () -> new AdminCierreMasivoHistorialController(null, identity));
        assertThrows(NullPointerException.class, () -> new AdminCierreMasivoHistorialController(historial, null));
    }
}
