package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse.localsse;

import co.edu.uco.asistenciasuco.application.exception.business.TooManyRequestsException;
import co.edu.uco.asistenciasuco.application.features.realtime.resolveraudiencia.AudienciaRealtimeGrupo;
import co.edu.uco.asistenciasuco.application.features.realtime.resolveraudiencia.primaryports.ResolverAudienciaRealtimeInputPort;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeEvent;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.realtime.localsse.ReactorRealtimeAdapter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import reactor.core.Disposable;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** TD-018 y TD-050: metricas de conexiones y de latencia de entrega del canal SSE. */
class MetricasDiagnosticoRealtimeTest {

    private static final UUID USUARIO = UUID.randomUUID();
    private static final UUID GRUPO = UUID.randomUUID();
    private static final AudienciaRealtimeGrupo TITULAR = new AudienciaRealtimeGrupo(true, false, false);

    private final SimpleMeterRegistry registro = new SimpleMeterRegistry();
    private final ReactorRealtimeAdapter adaptador = new ReactorRealtimeAdapter(registro);
    private final ResolverAudienciaRealtimeInputPort resolver = mock(ResolverAudienciaRealtimeInputPort.class);
    private final LocalSseRealtimeStreamGateway gateway = new LocalSseRealtimeStreamGateway(adaptador, resolver).conMetricas(registro);

    private double conexiones(final String metrica, final String canal) {
        return registro.find(metrica).tag("canal", canal).counters().stream().mapToDouble(c -> c.count()).sum();
    }

    @Test
    void cuentaAperturaYCierreConElMotivoPorCanal() {
        when(resolver.execute(new ResolverAudienciaRealtimeInputPort.Comando(USUARIO, GRUPO))).thenReturn(TITULAR);

        final Disposable grupo = gateway.subscribe(USUARIO, GRUPO).subscribe();
        final Disposable usuario = gateway.subscribeUsuario(USUARIO, false).subscribe();

        assertThat(conexiones(LocalSseRealtimeStreamGateway.METRICA_CONEXIONES_ABIERTAS, "grupo")).isEqualTo(1d);
        assertThat(conexiones(LocalSseRealtimeStreamGateway.METRICA_CONEXIONES_ABIERTAS, "usuario")).isEqualTo(1d);

        grupo.dispose();
        usuario.dispose();

        assertThat(registro.find(LocalSseRealtimeStreamGateway.METRICA_CONEXIONES_CERRADAS)
                .tag("canal", "grupo").tag("motivo", "cancel").counter().count()).isEqualTo(1d);
        assertThat(registro.find(LocalSseRealtimeStreamGateway.METRICA_CONEXIONES_CERRADAS)
                .tag("canal", "usuario").tag("motivo", "cancel").counter().count()).isEqualTo(1d);
    }

    @Test
    void cuentaLasConexionesRechazadasPorElTopeDelUsuario() {
        gateway.conMaximoConexionesPorUsuario(1);
        gateway.subscribeUsuario(USUARIO, false).subscribe();

        assertThrows(TooManyRequestsException.class, () -> gateway.subscribeUsuario(USUARIO, false));

        assertThat(conexiones(LocalSseRealtimeStreamGateway.METRICA_CONEXIONES_RECHAZADAS, "usuario")).isEqualTo(1d);
    }

    @Test
    void registraLaLatenciaDeEntregaDesdeLaPublicacionDelEvento() {
        when(resolver.execute(new ResolverAudienciaRealtimeInputPort.Comando(USUARIO, GRUPO))).thenReturn(TITULAR);
        final List<Object> recibidos = new CopyOnWriteArrayList<>();
        final Disposable suscripcion = gateway.subscribe(USUARIO, GRUPO).subscribe(recibidos::add);

        adaptador.publish(new RealtimeEvent(UUID.randomUUID(), "ASISTENCIAS_TOMA_ACTUALIZADAS", Instant.now().minusSeconds(2),
                null, null, null, Map.of("grupo", GRUPO.toString())));

        org.awaitility.Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> !recibidos.isEmpty());
        final var temporizador = registro.find(LocalSseRealtimeStreamGateway.METRICA_LATENCIA_ENTREGA).tag("canal", "grupo").timer();
        assertThat(temporizador.count()).isEqualTo(1L);
        assertThat(temporizador.totalTime(java.util.concurrent.TimeUnit.MILLISECONDS)).isGreaterThanOrEqualTo(1900d);
        suscripcion.dispose();
    }

    @Test
    void sinRegistroDeMetricasLaSuscripcionFuncionaIgual() {
        final LocalSseRealtimeStreamGateway sinMetricas = new LocalSseRealtimeStreamGateway(adaptador, resolver);

        StepVerifier.create(sinMetricas.subscribeUsuario(USUARIO, false)).thenCancel().verify(Duration.ofSeconds(2));

        assertThat(registro.find(LocalSseRealtimeStreamGateway.METRICA_CONEXIONES_ABIERTAS).counters()).isEmpty();
    }

    @Test
    void elRegistroDeMetricasEsObligatorio() {
        assertThrows(NullPointerException.class, () -> gateway.conMetricas(null));
    }
}
