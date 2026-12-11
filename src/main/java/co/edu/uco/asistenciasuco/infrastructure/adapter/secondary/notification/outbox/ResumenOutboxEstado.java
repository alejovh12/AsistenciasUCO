package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.notification.outbox;

import java.time.Instant;

/**
 * TD-011: conteo de notificaciones del outbox por codigo de estado ({@code PENDIENTE}, {@code RESERVADA},
 * {@code FALLIDA_REINTENTABLE}, {@code ENTREGADA}, {@code FALLIDA_DEFINITIVA}) y la creacion de la mas antigua de ese estado.
 */
public record ResumenOutboxEstado(String estado, long cantidad, Instant masAntigua) {
}
