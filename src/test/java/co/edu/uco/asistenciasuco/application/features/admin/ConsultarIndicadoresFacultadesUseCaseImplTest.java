package co.edu.uco.asistenciasuco.application.features.admin;

import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.features.admin.consultarindicadoresfacultades.primaryports.ConsultarIndicadoresFacultadesInputPort;
import co.edu.uco.asistenciasuco.application.features.admin.consultarindicadoresfacultades.usecase.impl.ConsultarIndicadoresFacultadesUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.FacultadQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.IndicadoresFacultadesProjection;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** E2E P3 F5: el caso de uso solo delega en la base y valida el ejecutor. */
class ConsultarIndicadoresFacultadesUseCaseImplTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private final FacultadQueryPort port = mock(FacultadQueryPort.class);

    @Test
    void devuelve_los_indicadores_de_la_base() {
        when(port.consultarIndicadoresFacultades(ACTOR)).thenReturn(new IndicadoresFacultadesProjection(7, 5, 2, 4));
        final var resultado = new ConsultarIndicadoresFacultadesUseCaseImpl(port)
                .execute(new ConsultarIndicadoresFacultadesInputPort.Comando(ACTOR));
        assertEquals(new ConsultarIndicadoresFacultadesInputPort.Resultado(7, 5, 2, 4), resultado);
    }

    @Test
    void rechaza_comando_o_ejecutor_nulos_y_puerto_nulo() {
        final var caso = new ConsultarIndicadoresFacultadesUseCaseImpl(port);
        final var sinEjecutor = new ConsultarIndicadoresFacultadesInputPort.Comando(null);
        assertThrows(ValidationException.class, () -> caso.execute(null));
        assertThrows(ValidationException.class, () -> caso.execute(sinEjecutor));
        assertThrows(NullPointerException.class, () -> new ConsultarIndicadoresFacultadesUseCaseImpl(null));
    }
}
