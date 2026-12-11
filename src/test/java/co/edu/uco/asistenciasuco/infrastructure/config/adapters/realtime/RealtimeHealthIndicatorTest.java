package co.edu.uco.asistenciasuco.infrastructure.config.adapters.realtime;

import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse.contract.RealtimeStreamGateway;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse.localsse.LocalSseRealtimeStreamGateway;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Status;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** TD-018: el indicador nunca tumba la API; informa DEGRADED si el relevo Redis tuvo que usar el envio local. */
class RealtimeHealthIndicatorTest {

    private final SimpleMeterRegistry registro = new SimpleMeterRegistry();
    private final RealtimeStreamGateway gateway = mock(RealtimeStreamGateway.class);

    @Test
    void sinRespaldosEstaUpConLosContadoresDelProveedor() {
        when(gateway.activeSubscribersCount()).thenReturn(3);
        Counter.builder("realtime.events.published").register(registro).increment(7);
        Counter.builder("realtime.events.dropped").register(registro).increment(2);

        final var salud = new RealtimeHealthIndicator(gateway, registro, "local-sse").health();

        assertThat(salud.getStatus()).isEqualTo(Status.UP);
        assertThat(salud.getDetails()).containsEntry("proveedor", "local-sse").containsEntry("suscriptoresActivos", 3)
                .containsEntry("eventosPublicados", 7L).containsEntry("eventosDescartados", 2L).containsEntry("relevoRespaldoLocal", 0L);
    }

    @Test
    void conRespaldoDelRelevoRedisQuedaDegradada() {
        Counter.builder("realtime.relay.fallback").register(registro).increment();

        final var salud = new RealtimeHealthIndicator(gateway, registro, "redis-sse").health();

        assertThat(salud.getStatus().getCode()).isEqualTo(RealtimeHealthIndicator.ESTADO_DEGRADADO);
        assertThat(salud.getDetails()).containsEntry("relevoRespaldoLocal", 1L);
    }

    @Test
    void losColaboradoresSonObligatorios() {
        assertThrows(NullPointerException.class, () -> new RealtimeHealthIndicator(null, registro, "x"));
        assertThrows(NullPointerException.class, () -> new RealtimeHealthIndicator(gateway, null, "x"));
        assertThrows(NullPointerException.class, () -> new RealtimeHealthIndicator(gateway, registro, null));
    }

    @Test
    void laConfiguracionActivaLasMetricasSoloEnElGatewaySse() throws Exception {
        final var configuracion = new RealtimeObservabilityConfiguration();
        final LocalSseRealtimeStreamGateway local = mock(LocalSseRealtimeStreamGateway.class);

        configuracion.realtimeMetricasActivadas(local, registro).afterPropertiesSet();
        configuracion.realtimeMetricasActivadas(gateway, registro).afterPropertiesSet();

        org.mockito.Mockito.verify(local).conMetricas(registro);
        assertThat(configuracion.realtimeHealthIndicator(gateway, registro, "local-sse").health().getStatus()).isEqualTo(Status.UP);
    }
}
