package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.admin;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.admin.consultarareas.primaryports.dto.AreaDTO;
import co.edu.uco.asistenciasuco.application.features.admin.consultarareaspaginadas.primaryports.ConsultarAreasPaginadasInputPort;
import co.edu.uco.asistenciasuco.application.features.admin.consultardecanos.primaryports.dto.DecanoDTO;
import co.edu.uco.asistenciasuco.application.features.admin.consultardecanospaginados.primaryports.ConsultarDecanosPaginadosInputPort;
import co.edu.uco.asistenciasuco.application.features.admin.consultarfacultades.primaryports.dto.FacultadDTO;
import co.edu.uco.asistenciasuco.application.features.admin.consultarfacultadespaginadas.primaryports.ConsultarFacultadesPaginadasInputPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.error.GlobalExceptionHandler;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.contract.AuthenticatedUserResolver;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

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

/** PAG-SERVIDOR lote 3: {@code GET /api/v1/admin/facultades/paginadas}, {@code /decanos/paginados} y {@code /areas/paginadas}. */
class AdminListadosPaginadosControllerTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID ID = UUID.randomUUID();

    private final ConsultarFacultadesPaginadasInputPort facultades = mock(ConsultarFacultadesPaginadasInputPort.class);
    private final ConsultarDecanosPaginadosInputPort decanos = mock(ConsultarDecanosPaginadosInputPort.class);
    private final ConsultarAreasPaginadasInputPort areas = mock(ConsultarAreasPaginadasInputPort.class);
    private final AuthenticatedUserResolver identity = () -> ACTOR;
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AdminListadosPaginadosController(facultades, decanos, areas, identity))
            .setControllerAdvice(new GlobalExceptionHandler(codigo -> java.util.Optional.empty())).build();

    @Test
    void facultades_devuelve_la_pagina_con_el_total_real() throws Exception {
        when(facultades.execute(new ConsultarFacultadesPaginadasInputPort.Comando(ACTOR, "inge", Boolean.FALSE, 2, 5))).thenReturn(
                new ConsultarFacultadesPaginadasInputPort.Resultado(List.of(new FacultadDTO(ID, "Ingenieria", UUID.randomUUID(), "UCO",
                        null, null, false, "NO", 4, 120)), 2, 5, 11));

        mvc.perform(get("/api/v1/admin/facultades/paginadas").param("busqueda", "inge").param("estaActiva", "false")
                        .param("pagina", "2").param("tamano", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos[0].nombreFacultad").value("Ingenieria"))
                .andExpect(jsonPath("$.elementos[0].totalEstudiantes").value(120))
                .andExpect(jsonPath("$.numeroPagina").value(2))
                .andExpect(jsonPath("$.totalElementos").value(11))
                .andExpect(jsonPath("$.totalPaginas").value(3));
    }

    @Test
    void decanos_sin_parametros_usa_la_pagina_por_defecto() throws Exception {
        when(decanos.execute(new ConsultarDecanosPaginadosInputPort.Comando(ACTOR, null, null, 1, 10))).thenReturn(
                new ConsultarDecanosPaginadosInputPort.Resultado(List.of(new DecanoDTO(ID, UUID.randomUUID(), "1017", "Ana Perez",
                        null, null, true)), 1, 10, 1));

        mvc.perform(get("/api/v1/admin/decanos/paginados"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos[0].nombreCompleto").value("Ana Perez"))
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    void areas_devuelve_la_pagina() throws Exception {
        when(areas.execute(new ConsultarAreasPaginadasInputPort.Comando(ACTOR, "soft", 1, 20))).thenReturn(
                new ConsultarAreasPaginadasInputPort.Resultado(List.of(new AreaDTO(ID, "ISW", "Software", true)), 1, 20, 1));

        mvc.perform(get("/api/v1/admin/areas/paginadas").param("busqueda", "soft").param("tamano", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos[0].codigo").value("ISW"))
                .andExpect(jsonPath("$.tamanoPagina").value(20));
    }

    @Test
    void pagina_o_tamano_invalidos_y_busqueda_larga_son_400_sin_consultar() throws Exception {
        mvc.perform(get("/api/v1/admin/facultades/paginadas").param("pagina", "0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/admin/decanos/paginados").param("tamano", "101")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/admin/areas/paginadas").param("busqueda", "x".repeat(101))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/admin/facultades/paginadas").param("estaActiva", "quiza")).andExpect(status().isBadRequest());
        verify(facultades, never()).execute(any());
        verify(decanos, never()).execute(any());
        verify(areas, never()).execute(any());
    }

    @Test
    void sin_el_perfil_es_403() throws Exception {
        when(areas.execute(any())).thenThrow(new ForbiddenException(MensajeUsuarioErrorCode.ACC_APP_001));

        mvc.perform(get("/api/v1/admin/areas/paginadas")).andExpect(status().isForbidden());
    }

    @Test
    void el_constructor_exige_sus_dependencias() {
        assertThrows(NullPointerException.class, () -> new AdminListadosPaginadosController(null, decanos, areas, identity));
        assertThrows(NullPointerException.class, () -> new AdminListadosPaginadosController(facultades, null, areas, identity));
        assertThrows(NullPointerException.class, () -> new AdminListadosPaginadosController(facultades, decanos, null, identity));
        assertThrows(NullPointerException.class, () -> new AdminListadosPaginadosController(facultades, decanos, areas, null));
    }
}
