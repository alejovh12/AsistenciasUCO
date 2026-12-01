package co.edu.uco.asistenciasuco.application.exception.business;

import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorDefinition;

/**
 * CULM-001 B.2: limite de intentos superado en un caso de uso (por ejemplo, por estudiante o por token del QR de
 * asistencia). Se publica como 429 con {@code Retry-After}; el codigo lo fija la definicion de error.
 */
public final class TooManyRequestsException extends BusinessException {

    private static final long serialVersionUID = 1L;

    private final long retryAfterSegundos;

    public TooManyRequestsException(final ErrorDefinition errorDefinition) {
        super(errorDefinition);
        this.retryAfterSegundos = 0L;
    }

    /**
     * Con marcadores {@code {}} en el mensaje y la espera exacta en segundos (E2E-C H-41): la respuesta lleva esa espera en
     * {@code Retry-After} en lugar del minuto por defecto.
     */
    public TooManyRequestsException(final ErrorDefinition errorDefinition, final Object[] argumentos, final long retryAfterSegundos) {
        super(errorDefinition, argumentos);
        this.retryAfterSegundos = Math.max(0L, retryAfterSegundos);
    }

    /** Espera exacta en segundos; {@code 0} si el caso de uso no la determina (rige la ventana de un minuto). */
    public long retryAfterSegundos() {
        return retryAfterSegundos;
    }
}
