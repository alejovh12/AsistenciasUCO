package co.edu.uco.asistenciasuco.application.secondaryports.security;

import java.time.Duration;

/**
 * E2E-C (H-41): contador de intentos FALLIDOS por clave dentro de una ventana deslizante, para bloquear un valor que se puede
 * adivinar por fuerza bruta (el PIN de matricula del estudiante autenticado). Solo se registran los fallos: los aciertos no
 * cuentan y los intentos rechazados por el propio bloqueo tampoco (no extienden la espera).
 */
public interface BloqueoIntentosFallidosPort {

    /**
     * Segundos que faltan para que la clave pueda volver a intentar; {@code 0} si no esta bloqueada (tiene menos de
     * {@code maximoFallos} fallos dentro de la ventana). Solo lectura.
     */
    long segundosDeBloqueo(String clave, int maximoFallos, Duration ventana);

    /** Registra un intento fallido de la clave. */
    void registrarFallo(String clave, Duration ventana);
}
