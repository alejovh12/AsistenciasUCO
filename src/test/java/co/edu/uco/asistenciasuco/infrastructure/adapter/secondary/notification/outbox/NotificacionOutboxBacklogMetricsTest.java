package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.notification.outbox;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** TD-011: gauges de pendientes y de antiguedad del outbox. */
class NotificacionOutboxBacklogMetricsTest {

    private static final Instant AHORA = Instant.parse("2026-12-10T12:00:00Z");

    private final SimpleMeterRegistry registro = new SimpleMeterRegistry();
    private final AtomicReference<Instant> reloj = new AtomicReference<>(AHORA);
    private final Clock clock = new Clock() {
        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(final java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return reloj.get();
        }
    };

    private static NotificacionOutboxRepository repositorioCon(final List<ResumenOutboxEstado> resumen, final AtomicInteger lecturas) {
        final NotificacionOutboxRepository repo = mock(NotificacionOutboxRepository.class);
        when(repo.resumenPorEstado()).thenAnswer(invocacion -> {
            lecturas.incrementAndGet();
            return resumen;
        });
        return repo;
    }

    private double gauge(final String estado) {
        return registro.get(NotificacionOutboxBacklogMetrics.METRICA_BACKLOG).tag("estado", estado).gauge().value();
    }

    @Test
    void publicaLasCantidadesPorEstadoYLaAntiguedadDeLoNoEntregado() {
        final var repo = repositorioCon(List.of(
                new ResumenOutboxEstado("PENDIENTE", 4, AHORA.minusSeconds(600)),
                new ResumenOutboxEstado("FALLIDA_REINTENTABLE", 1, AHORA.minusSeconds(1800)),
                new ResumenOutboxEstado("FALLIDA_DEFINITIVA", 2, AHORA.minusSeconds(90000)),
                new ResumenOutboxEstado("ENTREGADA", 50, AHORA.minusSeconds(99999))), new AtomicInteger());
        new NotificacionOutboxBacklogMetrics(repo, clock).registrar(registro);

        assertThat(gauge("PENDIENTE")).isEqualTo(4d);
        assertThat(gauge("RESERVADA")).isZero();
        assertThat(gauge("FALLIDA_REINTENTABLE")).isEqualTo(1d);
        assertThat(gauge("FALLIDA_DEFINITIVA")).isEqualTo(2d);
        // la mas antigua sin entregar es la fallida reintentable; ni la definitiva ni la entregada cuentan
        assertThat(registro.get(NotificacionOutboxBacklogMetrics.METRICA_ANTIGUEDAD).gauge().value()).isEqualTo(1800d);
    }

    @Test
    void sinFilasSinEntregarLaAntiguedadEsCero() {
        final var repo = repositorioCon(List.of(new ResumenOutboxEstado("ENTREGADA", 9, AHORA.minusSeconds(5))), new AtomicInteger());
        new NotificacionOutboxBacklogMetrics(repo, clock).registrar(registro);

        assertThat(registro.get(NotificacionOutboxBacklogMetrics.METRICA_ANTIGUEDAD).gauge().value()).isZero();
        assertThat(gauge("PENDIENTE")).isZero();
    }

    @Test
    void laLecturaSeRecuerdaPorLaVigenciaYSeRenuevaDespues() {
        final AtomicInteger lecturas = new AtomicInteger();
        final var repo = repositorioCon(List.of(new ResumenOutboxEstado("PENDIENTE", 1, null)), lecturas);
        final var metricas = new NotificacionOutboxBacklogMetrics(repo, clock);
        metricas.registrar(registro);

        gauge("PENDIENTE");
        gauge("RESERVADA");
        registro.get(NotificacionOutboxBacklogMetrics.METRICA_ANTIGUEDAD).gauge().value();
        assertThat(lecturas.get()).isEqualTo(1);

        reloj.set(AHORA.plus(NotificacionOutboxBacklogMetrics.VIGENCIA).plusSeconds(1));
        gauge("PENDIENTE");
        assertThat(lecturas.get()).isEqualTo(2);
        assertThat(metricas.cantidades()).containsEntry("PENDIENTE", 1L);
    }

    @Test
    void siLaLecturaFallaConservaElUltimoValorYNoPropagaLaExcepcion() {
        final NotificacionOutboxRepository repo = mock(NotificacionOutboxRepository.class);
        when(repo.resumenPorEstado())
                .thenReturn(List.of(new ResumenOutboxEstado("PENDIENTE", 3, null)))
                .thenThrow(new IllegalStateException("bd caida"))
                .thenThrow(new IllegalStateException("bd caida"))
                .thenReturn(null);
        new NotificacionOutboxBacklogMetrics(repo, clock).registrar(registro);
        assertThat(gauge("PENDIENTE")).isEqualTo(3d);

        reloj.set(reloj.get().plus(Duration.ofMinutes(1)));
        assertThat(gauge("PENDIENTE")).isEqualTo(3d);
        reloj.set(reloj.get().plus(Duration.ofMinutes(1)));
        assertThat(gauge("PENDIENTE")).isEqualTo(3d);

        reloj.set(reloj.get().plus(Duration.ofMinutes(1)));
        assertThat(gauge("PENDIENTE")).isZero();
    }

    @Test
    void losColaboradoresSonObligatorios() {
        final NotificacionOutboxRepository repo = mock(NotificacionOutboxRepository.class);
        assertThrows(NullPointerException.class, () -> new NotificacionOutboxBacklogMetrics(null, clock));
        assertThrows(NullPointerException.class, () -> new NotificacionOutboxBacklogMetrics(repo, null));
        assertThrows(NullPointerException.class, () -> new NotificacionOutboxBacklogMetrics(repo, clock).registrar(null));
    }

    @Test
    void elRepositorioPorDefectoNoTieneResumen() {
        final NotificacionOutboxRepository sinResumen = new NotificacionOutboxRepository() {
            @Override public void registrar(final RegistroNotificacion registro) { }
            @Override public List<NotificacionReservada> reservar(final int lote, final Duration lease, final String instancia) { return List.of(); }
            @Override public void marcarEntregada(final java.util.UUID id, final String instancia) { }
            @Override public void registrarFallo(final java.util.UUID id, final String instancia, final String codigoError, final String detalle,
                                                 final boolean reintentable, final int maxIntentos, final Duration base, final Duration max) { }
            @Override public int depurar(final int retencionDias, final int lote) { return 0; }
        };

        assertThat(sinResumen.resumenPorEstado()).isEmpty();
    }
}
