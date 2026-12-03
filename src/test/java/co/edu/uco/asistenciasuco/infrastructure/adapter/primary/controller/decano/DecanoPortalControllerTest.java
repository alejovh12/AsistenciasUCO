package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.decano;

import co.edu.uco.asistenciasuco.application.features.asistencia.common.PaginaResultado;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcoordinadores.primaryports.ConsultarCoordinadoresInputPort;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcoordinadores.primaryports.dto.CoordinadorDTO;
import co.edu.uco.asistenciasuco.application.features.decano.crearcoordinador.primaryports.CrearCoordinadorInputPort;
import co.edu.uco.asistenciasuco.application.features.decano.crearcoordinador.primaryports.dto.CrearCoordinadorDTO;
import co.edu.uco.asistenciasuco.application.features.decano.crearcoordinador.primaryports.dto.CrearCoordinadorResultadoDTO;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.error.GlobalExceptionHandler;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.contract.AuthenticatedUserResolver;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DecanoPortalControllerTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID PROGRAMA = UUID.randomUUID();

    private final ConsultarCoordinadoresInputPort consultarCoordinadores = mock(ConsultarCoordinadoresInputPort.class);
    private final CrearCoordinadorInputPort crearCoordinador = mock(CrearCoordinadorInputPort.class);
    private final AuthenticatedUserResolver identity = () -> ACTOR;
    private final DecanoPortalController controller =
            new DecanoPortalController(consultarCoordinadores, crearCoordinador, identity);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(new GlobalExceptionHandler(codigo -> java.util.Optional.empty())).build();

    @Test
    void consultarCoordinadores_paginado_devuelve_api_page_response() throws Exception {
        when(consultarCoordinadores.execute(ACTOR, null, null, null, 1, 10)).thenReturn(new PaginaResultado<>(
                List.of(new CoordinadorDTO(UUID.randomUUID(), UUID.randomUUID(), "123456", "Ana Perez", PROGRAMA, "Ingenieria", true)),
                1, 10, 1));

        mvc.perform(get("/api/v1/decano/coordinadores").param("pagina", "1").param("tamano", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exitoso").value(true))
                .andExpect(jsonPath("$.elementos[0].nombreCompleto").value("Ana Perez"))
                .andExpect(jsonPath("$.numeroPagina").value(1))
                .andExpect(jsonPath("$.tamanoPagina").value(10))
                .andExpect(jsonPath("$.totalElementos").value(1));

        verify(consultarCoordinadores).execute(ACTOR, null, null, null, 1, 10);
    }

    @Test
    void consultarCoordinadores_traslada_busqueda_estado_y_sin_programa_al_puerto() throws Exception {
        when(consultarCoordinadores.execute(ACTOR, "ana", true, false, 2, 5)).thenReturn(new PaginaResultado<>(
                List.of(new CoordinadorDTO(UUID.randomUUID(), UUID.randomUUID(), "123456", "Ana Perez", PROGRAMA, "Ingenieria",
                        true, "Ana", null, "Perez", null, "ana@uco.edu.co", true, "Facultad", 3, 2, "Ana", "Perez")),
                2, 5, 11));

        mvc.perform(get("/api/v1/decano/coordinadores").param("pagina", "2").param("tamano", "5")
                        .param("busqueda", "ana").param("estaActivo", "true").param("sinPrograma", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos[0].nombres").value("Ana"))
                .andExpect(jsonPath("$.elementos[0].apellidos").value("Perez"))
                .andExpect(jsonPath("$.elementos[0].totalDocentes").value(3))
                .andExpect(jsonPath("$.numeroPagina").value(2))
                .andExpect(jsonPath("$.tamanoPagina").value(5))
                .andExpect(jsonPath("$.totalElementos").value(11))
                .andExpect(jsonPath("$.totalPaginas").value(3));

        verify(consultarCoordinadores).execute(ACTOR, "ana", true, false, 2, 5);
    }

    @Test
    void consultarCoordinadores_tamano_fuera_de_rango_responde_400() throws Exception {
        mvc.perform(get("/api/v1/decano/coordinadores").param("tamano", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PAG_001"))
                .andExpect(jsonPath("$.details[0].field").value("tamano"));
        mvc.perform(get("/api/v1/decano/coordinadores").param("estaActivo", "quizas"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void consultarCoordinadores_pagina_invalida_responde_400() throws Exception {
        mvc.perform(get("/api/v1/decano/coordinadores").param("pagina", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.code").value("PAG_001"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.details[0].field").value("pagina"));
    }

    @Test
    void crearCoordinador_mapea_cuerpo_de_la_peticion_al_dto() throws Exception {
        final String body = "{\"numeroIdentificacion\":\"123456789\",\"primerNombre\":\"Ana\",\"segundoNombre\":\"Maria\","
                + "\"primerApellido\":\"Perez\",\"segundoApellido\":\"Gomez\",\"correo\":\"ana@uco.edu.co\","
                + "\"idPrograma\":\"" + PROGRAMA + "\"}";
        final UUID idCoordinador = UUID.randomUUID();
        when(crearCoordinador.execute(any())).thenReturn(new CrearCoordinadorResultadoDTO(idCoordinador, PROGRAMA, null));

        // DEC-065 (5): ya no responde data=null; trae el coordinador y el programa vinculado.
        mvc.perform(post("/api/v1/decano/coordinadores").contentType("application/json").content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exitoso").value(true))
                .andExpect(jsonPath("$.datos.idCoordinador").value(idCoordinador.toString()))
                .andExpect(jsonPath("$.datos.idPrograma").value(PROGRAMA.toString()))
                .andExpect(jsonPath("$.datos.nombrePrograma").doesNotExist());

        final ArgumentCaptor<CrearCoordinadorDTO> captor = ArgumentCaptor.forClass(CrearCoordinadorDTO.class);
        verify(crearCoordinador).execute(captor.capture());
        assertEquals("Ana", captor.getValue().primerNombre());
        assertEquals(PROGRAMA, captor.getValue().idPrograma());
        assertEquals(ACTOR, captor.getValue().usuario());
        assertNull(captor.getValue().programaNuevo());
    }

    /** El tipo de documento elegido en el formulario llega al caso de uso (antes el controlador pasaba null y se guardaba CC). */
    @Test
    void crearCoordinador_traslada_el_tipo_de_documento_elegido() throws Exception {
        final UUID tipoPasaporte = UUID.randomUUID();
        final String body = "{\"tipoIdentificacionId\":\"" + tipoPasaporte + "\",\"numeroIdentificacion\":\"123456789\","
                + "\"primerNombre\":\"Ana\",\"primerApellido\":\"Perez\",\"correo\":\"ana@uco.edu.co\","
                + "\"idPrograma\":\"" + PROGRAMA + "\"}";
        when(crearCoordinador.execute(any())).thenReturn(new CrearCoordinadorResultadoDTO(UUID.randomUUID(), PROGRAMA, null));

        mvc.perform(post("/api/v1/decano/coordinadores").contentType("application/json").content(body))
                .andExpect(status().isOk());

        final ArgumentCaptor<CrearCoordinadorDTO> captor = ArgumentCaptor.forClass(CrearCoordinadorDTO.class);
        verify(crearCoordinador).execute(captor.capture());
        assertEquals(tipoPasaporte, captor.getValue().tipoIdentificacionId());
    }

    @Test
    void h63_crearCoordinador_con_idPrograma_null_explicito_y_programaNuevo_crea_el_programa() throws Exception {
        final UUID idCoordinador = UUID.randomUUID();
        final UUID idPrograma = UUID.randomUUID();
        when(crearCoordinador.execute(any())).thenReturn(new CrearCoordinadorResultadoDTO(idCoordinador, idPrograma, "Ingenieria Civil"));
        final String body = "{\"numeroIdentificacion\":\"123456789\",\"primerNombre\":\"Ana\",\"primerApellido\":\"Perez\","
                + "\"correo\":\"ana@uco.edu.co\",\"idPrograma\":null,\"programaNuevo\":{\"nombre\":\"Ingenieria Civil\","
                + "\"idTipoPrograma\":\"" + UUID.randomUUID() + "\"}}";

        mvc.perform(post("/api/v1/decano/coordinadores").contentType("application/json").content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.idPrograma").value(idPrograma.toString()))
                .andExpect(jsonPath("$.datos.nombrePrograma").value("Ingenieria Civil"));

        final ArgumentCaptor<CrearCoordinadorDTO> captor = ArgumentCaptor.forClass(CrearCoordinadorDTO.class);
        verify(crearCoordinador).execute(captor.capture());
        assertNull(captor.getValue().idPrograma());
        assertEquals("Ingenieria Civil", captor.getValue().programaNuevo().nombre());
    }

    @Test
    void dec065_crearCoordinador_con_programa_nuevo_mapea_el_bloque_y_devuelve_el_programa_creado() throws Exception {
        final UUID tipoPrograma = UUID.randomUUID();
        final UUID modalidad = UUID.randomUUID();
        final UUID jornada = UUID.randomUUID();
        final UUID idCoordinador = UUID.randomUUID();
        final UUID idPrograma = UUID.randomUUID();
        when(crearCoordinador.execute(any())).thenReturn(new CrearCoordinadorResultadoDTO(idCoordinador, idPrograma, "Ingenieria de Sistemas"));
        final String body = "{\"numeroIdentificacion\":\"123456789\",\"primerNombre\":\"Ana\",\"primerApellido\":\"Perez\","
                + "\"correo\":\"ana@uco.edu.co\",\"password\":\"Clave123!\",\"programaNuevo\":{\"nombre\":\"Ingenieria de Sistemas\","
                + "\"idTipoPrograma\":\"" + tipoPrograma + "\",\"idModalidad\":\"" + modalidad + "\",\"idJornada\":\"" + jornada + "\"}}";

        mvc.perform(post("/api/v1/decano/coordinadores").contentType("application/json").content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.idCoordinador").value(idCoordinador.toString()))
                .andExpect(jsonPath("$.datos.idPrograma").value(idPrograma.toString()))
                .andExpect(jsonPath("$.datos.nombrePrograma").value("Ingenieria de Sistemas"));

        final ArgumentCaptor<CrearCoordinadorDTO> captor = ArgumentCaptor.forClass(CrearCoordinadorDTO.class);
        verify(crearCoordinador).execute(captor.capture());
        assertNull(captor.getValue().idPrograma());
        assertEquals("Ingenieria de Sistemas", captor.getValue().programaNuevo().nombre());
        assertEquals(tipoPrograma, captor.getValue().programaNuevo().idTipoPrograma());
        assertEquals(modalidad, captor.getValue().programaNuevo().idModalidad());
        assertEquals(jornada, captor.getValue().programaNuevo().idJornada());
    }

    @Test
    void dec065_crearCoordinador_con_programa_y_programa_nuevo_a_la_vez_es_400() throws Exception {
        doThrow(new ValidationException("Indique un programa existente o un programa nuevo, no ambos."))
                .when(crearCoordinador).execute(any());
        final String body = "{\"numeroIdentificacion\":\"123456789\",\"primerNombre\":\"Ana\",\"idPrograma\":\"" + PROGRAMA
                + "\",\"programaNuevo\":{\"nombre\":\"P\",\"idTipoPrograma\":\"" + UUID.randomUUID() + "\"}}";

        mvc.perform(post("/api/v1/decano/coordinadores").contentType("application/json").content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void crearCoordinador_con_peticion_nula_mapea_campos_nulos() {
        when(crearCoordinador.execute(any())).thenReturn(new CrearCoordinadorResultadoDTO(UUID.randomUUID(), null, null));

        controller.crearCoordinador(null);

        final ArgumentCaptor<CrearCoordinadorDTO> captor = ArgumentCaptor.forClass(CrearCoordinadorDTO.class);
        verify(crearCoordinador).execute(captor.capture());
        assertNull(captor.getValue().numeroIdentificacion());
        assertEquals(ACTOR, captor.getValue().usuario());
    }
}
