package co.edu.uco.asistenciasuco.infrastructure.config.adapters.realtime;

import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse.contract.RealtimeStreamGateway;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse.localsse.LocalSseRealtimeStreamGateway;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * TD-018/TD-050: publica el indicador de salud del tiempo real (las metricas de conexiones y de latencia las registra el
 * gateway SSE). Vive aparte para servir a los dos proveedores ({@code local-sse} y {@code redis-sse}).
 */
@Configuration(proxyBeanMethods = false)
public class RealtimeObservabilityConfiguration {

    /**
     * Activa las metricas de conexiones y de latencia del gateway SSE (sirve a {@code local-sse} y a {@code redis-sse}, que
     * comparten el gateway). Cualquier otro gateway no las emite.
     */
    @Bean
    public InitializingBean realtimeMetricasActivadas(final RealtimeStreamGateway gateway, final MeterRegistry meterRegistry) {
        return () -> {
            if (gateway instanceof LocalSseRealtimeStreamGateway local) {
                local.conMetricas(meterRegistry);
            }
        };
    }

    @Bean
    public RealtimeHealthIndicator realtimeHealthIndicator(
            final RealtimeStreamGateway gateway,
            final MeterRegistry meterRegistry,
            @Value("${app.adapters.realtime.provider:local-sse}") final String proveedor
    ) {
        return new RealtimeHealthIndicator(gateway, meterRegistry, proveedor);
    }
}
