package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.docente;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.docente.consultarasignaturas.primaryports.dto.AsignaturaDocenteDTO;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.ConsultarGruposDocentePaginadosInputPort;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.dto.ConsultarGruposDocentePaginadosDTO;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.dto.GruposDocentePaginaDTO;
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

/** PAG-SERVIDOR lote 1: {@code GET /api/v1/docente/grupos}. */
class DocenteGruposPaginadosControllerTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID TIPO = UUID.randomUUID();
    private static final UUID GRUPO = UUID.randomUUID();

    private final ConsultarGruposDocentePaginadosInputPort grupos = mock(ConsultarGruposDocentePaginadosInputPort.class);
    private final AuthenticatedUserResolver identity = () -> ACTOR;
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new DocenteGruposPaginadosController(grupos, identity))
            .setControllerAdvice(new GlobalExceptionHandler(codigo -> java.util.Optional.empty())).build();

    @Test
    void devuelve_la_pagina_del_servidor_con_el_total_real() throws Exception {
        when(grupos.execute(new ConsultarGruposDocentePaginadosDTO(ACTOR, "calc", TIPO, GRUPO, true, 2, 15))).thenReturn(
                new GruposDocentePaginaDTO(List.of(new AsignaturaDocenteDTO(UUID.randomUUID(), "Calculo", GRUPO, "G1", UUID.randomUUID(),
                        "Sistemas", TIPO, "Pregrado", 12, 30, "Ana", UUID.randomUUID(), "2026-2", "MAT101")), 31));

        mvc.perform(get("/api/v1/docente/grupos").param("busqueda", "calc").param("idTipoPrograma", TIPO.toString())
                        .param("grupoId", GRUPO.toString()).param("soloPeriodoVigente", "true").param("pagina", "2").param("tamano", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exitoso").value(true))
                .andExpect(jsonPath("$.elementos[0].codigoAsignatura").value("MAT101"))
                .andExpect(jsonPath("$.elementos[0].idGrupo").value(GRUPO.toString()))
                .andExpect(jsonPath("$.numeroPagina").value(2))
                .andExpect(jsonPath("$.tamanoPagina").value(15))
                .andExpect(jsonPath("$.totalElementos").value(31))
                .andExpect(jsonPath("$.totalPaginas").value(3));
    }

    @Test
    void sin_parametros_usa_la_pagina_por_defecto() throws Exception {
        when(grupos.execute(new ConsultarGruposDocentePaginadosDTO(ACTOR, null, null, null, null, 1, 10)))
                .thenReturn(new GruposDocentePaginaDTO(List.of(), 0));

        mvc.perform(get("/api/v1/docente/grupos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(0))
                .andExpect(jsonPath("$.numeroPagina").value(1));
    }

    @Test
    void pagina_o_tamano_invalidos_y_busqueda_larga_son_400_sin_consultar() throws Exception {
        mvc.perform(get("/api/v1/docente/grupos").param("pagina", "0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/docente/grupos").param("tamano", "101")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/docente/grupos").param("busqueda", "x".repeat(101))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/docente/grupos").param("idTipoPrograma", "no-uuid")).andExpect(status().isBadRequest());
        verify(grupos, never()).execute(any());
    }

    @Test
    void quien_no_es_docente_recibe_403() throws Exception {
        when(grupos.execute(any())).thenThrow(new ForbiddenException(MensajeUsuarioErrorCode.ACC_APP_003));

        mvc.perform(get("/api/v1/docente/grupos")).andExpect(status().isForbidden());
    }

    @Test
    void el_constructor_exige_sus_dependencias() {
        assertThrows(NullPointerException.class, () -> new DocenteGruposPaginadosController(null, identity));
        assertThrows(NullPointerException.class, () -> new DocenteGruposPaginadosController(grupos, null));
    }
}
