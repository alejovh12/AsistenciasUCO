package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.notification.outbox;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.ToDoubleFunction;

/**
 * TD-011: metricas de pendientes del outbox para operar la entrega durable. La entrega ya es durable (reserva con lease,
 * reintentos con backoff, marcado como entregada y recuperacion de reservas vencidas tras una caida); esto agrega lo que
 * faltaba para verlo en produccion:
 *
 * <ul>
 *   <li>{@code notification.outbox.backlog{estado}}: notificaciones por estado (pendiente, reservada, fallida reintentable y
 *       fallida definitiva).</li>
 *   <li>{@code notification.outbox.oldest.age.seconds}: antiguedad de la notificacion sin entregar mas vieja; si crece, el
 *       Servicio de Notificaciones o el despachador no avanzan.</li>
 * </ul>
 *
 * <p>La lectura (una consulta agrupada sobre las vistas, sin bloqueos) se recuerda {@link #VIGENCIA}; si falla se conserva el
 * ultimo valor y se avisa una vez por fallo, nunca se propaga al scrape de Prometheus.</p>
 */
public final class NotificacionOutboxBacklogMetrics {

    private static final Logger LOGGER = LoggerFactory.getLogger(NotificacionOutboxBacklogMetrics.class);

    static final Duration VIGENCIA = Duration.ofSeconds(30);
    static final String METRICA_BACKLOG = "notification.outbox.backlog";
    static final String METRICA_ANTIGUEDAD = "notification.outbox.oldest.age.seconds";
    static final List<String> ESTADOS_VISIBLES = List.of("PENDIENTE", "RESERVADA", "FALLIDA_REINTENTABLE", "FALLIDA_DEFINITIVA");
    private static final Set<String> ESTADOS_SIN_ENTREGAR = Set.of("PENDIENTE", "RESERVADA", "FALLIDA_REINTENTABLE");

    private final NotificacionOutboxRepository repository;
    private final Clock clock;
    private List<ResumenOutboxEstado> ultimo = List.of();
    private Instant leidoEn = Instant.MIN;
    private boolean fallando;

    public NotificacionOutboxBacklogMetrics(final NotificacionOutboxRepository repository, final Clock clock) {
        this.repository = Objects.requireNonNull(repository, "NotificacionOutboxRepository es obligatorio.");
        this.clock = Objects.requireNonNull(clock, "Clock es obligatorio.");
    }

    public void registrar(final MeterRegistry registro) {
        Objects.requireNonNull(registro, "MeterRegistry es obligatorio.");
        for (final String estado : ESTADOS_VISIBLES) {
            Gauge.builder(METRICA_BACKLOG, this, metricas -> metricas.cantidad(estado))
                    .description("Notificaciones del outbox por estado.")
                    .tag("estado", estado)
                    .register(registro);
        }
        final ToDoubleFunction<NotificacionOutboxBacklogMetrics> antiguedad = NotificacionOutboxBacklogMetrics::antiguedadSegundos;
        Gauge.builder(METRICA_ANTIGUEDAD, this, antiguedad)
                .description("Antiguedad en segundos de la notificacion sin entregar mas vieja del outbox (0 si no hay).")
                .baseUnit("seconds")
                .register(registro);
    }

    double cantidad(final String estado) {
        return resumen().stream().filter(fila -> estado.equals(fila.estado())).mapToLong(ResumenOutboxEstado::cantidad).sum();
    }

    double antiguedadSegundos() {
        final Instant masAntigua = resumen().stream()
                .filter(fila -> ESTADOS_SIN_ENTREGAR.contains(fila.estado()) && fila.masAntigua() != null)
                .map(ResumenOutboxEstado::masAntigua)
                .min(Instant::compareTo)
                .orElse(null);
        if (masAntigua == null) {
            return 0d;
        }
        return Math.max(0L, Duration.between(masAntigua, clock.instant()).toSeconds());
    }

    private synchronized List<ResumenOutboxEstado> resumen() {
        final Instant ahora = clock.instant();
        if (Duration.between(leidoEn, ahora).compareTo(VIGENCIA) < 0) {
            return ultimo;
        }
        leidoEn = ahora;
        try {
            final List<ResumenOutboxEstado> leido = repository.resumenPorEstado();
            ultimo = leido == null ? List.of() : leido;
            fallando = false;
        } catch (final RuntimeException excepcion) {
            if (!fallando) {
                LOGGER.warn("No se pudo leer el resumen del outbox de notificaciones; se conserva el ultimo valor. causa={}",
                        excepcion.getClass().getSimpleName());
            }
            fallando = true;
        }
        return ultimo;
    }

    /** Solo para pruebas: ultimo resumen leido por estado. */
    Map<String, Long> cantidades() {
        final Map<String, Long> mapa = new java.util.TreeMap<>();
        resumen().forEach(fila -> mapa.put(fila.estado(), fila.cantidad()));
        return mapa;
    }
}
