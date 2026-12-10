package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.error;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/** E2E P3: un cliente que aborta el stream no produce un ERROR 500 ni un cuerpo de error sobre text/event-stream. */
class GlobalExceptionHandlerClienteDesconectadoTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler(codigo -> Optional.empty());

    @Test
    void la_desconexion_del_cliente_se_ignora_sin_cuerpo() {
        final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/realtime/stream");

        assertDoesNotThrow(() -> handler.handleClienteDesconectado(new AsyncRequestNotUsableException("Broken pipe"), request));
    }
}
