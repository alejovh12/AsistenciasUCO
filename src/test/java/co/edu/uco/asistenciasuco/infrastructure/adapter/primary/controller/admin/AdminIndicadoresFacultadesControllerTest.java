package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.admin;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.admin.consultarindicadoresfacultades.primaryports.ConsultarIndicadoresFacultadesInputPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.error.GlobalExceptionHandler;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.contract.AuthenticatedUserResolver;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E2E P3 F5: {@code GET /api/v1/admin/facultades/indicadores}. */
class AdminIndicadoresFacultadesControllerTest {

    private static final UUID ACTOR = UUID.randomUUID();

    private final ConsultarIndicadoresFacultadesInputPort indicadores = mock(ConsultarIndicadoresFacultadesInputPort.class);
    private final AuthenticatedUserResolver identity = () -> ACTOR;
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AdminIndicadoresFacultadesController(indicadores, identity))
            .setControllerAdvice(new GlobalExceptionHandler(codigo -> java.util.Optional.empty())).build();

    @Test
    void devuelve_los_cuatro_indicadores() throws Exception {
        when(indicadores.execute(new ConsultarIndicadoresFacultadesInputPort.Comando(ACTOR)))
                .thenReturn(new ConsultarIndicadoresFacultadesInputPort.Resultado(7, 5, 2, 4));

        mvc.perform(get("/api/v1/admin/facultades/indicadores"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exitoso").value(true))
                .andExpect(jsonPath("$.datos.total").value(7))
                .andExpect(jsonPath("$.datos.activas").value(5))
                .andExpect(jsonPath("$.datos.inactivas").value(2))
                .andExpect(jsonPath("$.datos.conDecano").value(4));
    }

    @Test
    void un_perfil_sin_acceso_recibe_403() throws Exception {
        when(indicadores.execute(new ConsultarIndicadoresFacultadesInputPort.Comando(ACTOR)))
                .thenThrow(new ForbiddenException(MensajeUsuarioErrorCode.SEC_001));

        mvc.perform(get("/api/v1/admin/facultades/indicadores")).andExpect(status().isForbidden());
    }
}
