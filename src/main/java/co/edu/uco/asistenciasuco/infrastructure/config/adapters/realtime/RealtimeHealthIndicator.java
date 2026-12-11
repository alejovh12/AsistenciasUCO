package co.edu.uco.asistenciasuco.infrastructure.config.adapters.realtime;

import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse.contract.RealtimeStreamGateway;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;

import java.util.Objects;

/**
 * TD-018: diagnostico del tiempo real en produccion en {@code /actuator/health} (componente {@code realtime}).
 *
 * <p>El tiempo real es secundario respecto a la operacion de negocio, asi que este indicador nunca pone la API en {@code DOWN}
 * ni forma parte de {@code readiness}: informa el proveedor activo, los clientes SSE conectados de esta replica, los eventos
 * descartados y las veces que el relevo Redis recurrio al envio local. Si el relevo tuvo que degradarse
 * ({@code realtime.relay.fallback}) el estado es {@code DEGRADED}, que el monitoreo debe vigilar. Los detalles solo salen si
 * {@code management.endpoint.health.show-details} lo permite.</p>
 */
public final class RealtimeHealthIndicator implements HealthIndicator {

    static final String ESTADO_DEGRADADO = "DEGRADED";

    private final RealtimeStreamGateway gateway;
    private final MeterRegistry registro;
    private final String proveedor;

    public RealtimeHealthIndicator(final RealtimeStreamGateway gateway, final MeterRegistry registro, final String proveedor) {
        this.gateway = Objects.requireNonNull(gateway, "RealtimeStreamGateway es obligatorio.");
        this.registro = Objects.requireNonNull(registro, "MeterRegistry es obligatorio.");
        this.proveedor = Objects.requireNonNull(proveedor, "El proveedor realtime es obligatorio.");
    }

    @Override
    public Health health() {
        final double respaldos = contador("realtime.relay.fallback");
        final Health.Builder estado = respaldos > 0 ? Health.status(ESTADO_DEGRADADO) : Health.up();
        return estado
                .withDetail("proveedor", proveedor)
                .withDetail("suscriptoresActivos", gateway.activeSubscribersCount())
                .withDetail("eventosPublicados", (long) contador("realtime.events.published"))
                .withDetail("eventosDescartados", (long) contador("realtime.events.dropped"))
                .withDetail("relevoRespaldoLocal", (long) respaldos)
                .build();
    }

    private double contador(final String nombre) {
        final Counter contador = registro.find(nombre).counter();
        return contador == null ? 0d : contador.count();
    }
}
