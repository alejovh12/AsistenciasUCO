package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.error;

import co.edu.uco.asistenciasuco.application.exception.catalog.DependenciaErrorCode;
import co.edu.uco.asistenciasuco.application.exception.internal.InternalApplicationException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** TD-007, revision: el 503 de un interbloqueo o lock timeout lleva Retry-After como la base de datos no disponible. */
class GlobalExceptionHandlerBloqueoRetryAfterTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler(codigo -> Optional.empty());

    @Test
    void el_503_de_bloqueo_responde_con_retry_after() {
        final var request = new MockHttpServletRequest("POST", "/api/v1/x");
        request.setRequestURI("/api/v1/x");

        final var respuesta = handler.handleApplication(
                InternalApplicationException.servicioNoDisponible(DependenciaErrorCode.ERR_BD_NO_DISPONIBLE, null), request);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, respuesta.getStatusCode());
        assertEquals(GlobalExceptionHandler.RETRY_AFTER_SEGUNDOS, respuesta.getHeaders().getFirst(HttpHeaders.RETRY_AFTER));
        assertEquals("ERR_BD_NO_DISPONIBLE", respuesta.getBody().code());
    }
}
