package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.error;

import co.edu.uco.asistenciasuco.application.exception.business.TooManyRequestsException;
import co.edu.uco.asistenciasuco.application.features.asistenciaqr.exception.AsistenciaQrErrorCode;
import co.edu.uco.asistenciasuco.application.features.matriculaqr.exception.MatriculaQrErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * E2E-C (H-41): un 429 de caso de uso con espera exacta la informa en {@code Retry-After} y en el mensaje; sin espera exacta
 * rige la ventana de un minuto (CULM-001 B.2).
 */
class GlobalExceptionHandlerRetryAfterTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler(codigo -> Optional.empty());

    private static MockHttpServletRequest request() {
        final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/estudiante/matricular-grupo");
        request.setRequestURI("/api/v1/estudiante/matricular-grupo");
        return request;
    }

    @Test
    void el_bloqueo_con_espera_exacta_responde_429_con_retry_after_y_el_texto_con_la_espera() {
        final var bloqueo = new TooManyRequestsException(MatriculaQrErrorCode.MQR_010, new Object[]{"14 minutos"}, 810L);

        final ResponseEntity<ApiErrorResponse> respuesta = handler.handleApplication(bloqueo, request());

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, respuesta.getStatusCode());
        assertEquals("810", respuesta.getHeaders().getFirst(HttpHeaders.RETRY_AFTER));
        assertEquals("MQR_010", respuesta.getBody().code());
        assertTrue(respuesta.getBody().message().contains("14 minutos"), respuesta.getBody().message());
    }

    @Test
    void un_limite_sin_espera_exacta_conserva_el_minuto_por_defecto() {
        final var limite = new TooManyRequestsException(AsistenciaQrErrorCode.AQR_011);

        final ResponseEntity<ApiErrorResponse> respuesta = handler.handleApplication(limite, request());

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, respuesta.getStatusCode());
        assertEquals(GlobalExceptionHandler.RETRY_AFTER_SEGUNDOS, respuesta.getHeaders().getFirst(HttpHeaders.RETRY_AFTER));
    }

    @Test
    void una_espera_exacta_no_positiva_cae_al_minuto_por_defecto() {
        final var limite = new TooManyRequestsException(MatriculaQrErrorCode.MQR_010, new Object[]{"1 segundo"}, -5L);

        assertEquals(0L, limite.retryAfterSegundos());
        assertEquals(GlobalExceptionHandler.RETRY_AFTER_SEGUNDOS,
                handler.handleApplication(limite, request()).getHeaders().getFirst(HttpHeaders.RETRY_AFTER));
    }
}
