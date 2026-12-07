package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.estudiante;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.asistencia.common.dto.IndicadoresAsistenciaDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.primaryports.dto.MateriaEstudianteDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.ConsultarMateriasEstudiantePaginadasInputPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.dto.ConsultarMateriasEstudiantePaginadasDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.dto.MateriasEstudiantePaginaDTO;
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

/** PAG-SERVIDOR lote 1: {@code GET /api/v1/estudiante/materias/paginadas}. */
class EstudianteMateriasPaginadasControllerTest {

    private static final UUID ACTOR = UUID.randomUUID();

    private final ConsultarMateriasEstudiantePaginadasInputPort materias = mock(ConsultarMateriasEstudiantePaginadasInputPort.class);
    private final AuthenticatedUserResolver identity = () -> ACTOR;
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new EstudianteMateriasPaginadasController(materias, identity))
            .setControllerAdvice(new GlobalExceptionHandler(codigo -> java.util.Optional.empty())).build();

    @Test
    void devuelve_la_pagina_del_servidor_con_codigo_docente_y_total() throws Exception {
        when(materias.execute(new ConsultarMateriasEstudiantePaginadasDTO(ACTOR, "ana", 1, 15))).thenReturn(new MateriasEstudiantePaginaDTO(
                List.of(new MateriaEstudianteDTO(UUID.randomUUID(), "Calculo", UUID.randomUUID(), "G1",
                        IndicadoresAsistenciaDTO.sinSesiones(null, null), 3, null, null, "I", "Inscrita", true, "MAT101", "Ana Perez")),
                16));

        mvc.perform(get("/api/v1/estudiante/materias/paginadas").param("busqueda", "ana").param("pagina", "1").param("tamano", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos[0].codigoAsignatura").value("MAT101"))
                .andExpect(jsonPath("$.elementos[0].nombreDocente").value("Ana Perez"))
                .andExpect(jsonPath("$.elementos[0].esMatriculaActiva").value(true))
                .andExpect(jsonPath("$.totalElementos").value(16))
                .andExpect(jsonPath("$.totalPaginas").value(2));
    }

    @Test
    void pagina_invalida_o_busqueda_larga_son_400_sin_consultar() throws Exception {
        mvc.perform(get("/api/v1/estudiante/materias/paginadas").param("pagina", "-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/estudiante/materias/paginadas").param("busqueda", "y".repeat(101))).andExpect(status().isBadRequest());
        verify(materias, never()).execute(any());
    }

    @Test
    void quien_no_es_estudiante_recibe_403() throws Exception {
        when(materias.execute(any())).thenThrow(new ForbiddenException(MensajeUsuarioErrorCode.ACC_APP_004));

        mvc.perform(get("/api/v1/estudiante/materias/paginadas")).andExpect(status().isForbidden());
    }

    @Test
    void el_constructor_exige_sus_dependencias() {
        assertThrows(NullPointerException.class, () -> new EstudianteMateriasPaginadasController(null, identity));
        assertThrows(NullPointerException.class, () -> new EstudianteMateriasPaginadasController(materias, null));
    }
}
