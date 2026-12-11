package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse.localsse;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.business.TooManyRequestsException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.realtime.resolveraudiencia.AudienciaRealtimeGrupo;
import co.edu.uco.asistenciasuco.application.features.realtime.resolveraudiencia.primaryports.ResolverAudienciaRealtimeInputPort;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeEvent;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorKind;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse.response.RealtimeEventResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.realtime.localsse.ReactorRealtimeAdapter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * TD-104: tope de conexiones SSE por usuario (429 RTM_001 al excederlo; la conexion cerrada libera su cupo) y revalidacion
 * del ambito del canal del grupo cuando vence la vigencia (si el usuario lo perdio, el stream se cierra y el cliente, al
 * reconectar, recibe 403).
 */
class LimiteYRevalidacionRealtimeTest {

    private static final UUID USUARIO = UUID.randomUUID();
    private static final UUID OTRO_USUARIO = UUID.randomUUID();
    private static final UUID GRUPO = UUID.randomUUID();
    private static final AudienciaRealtimeGrupo TITULAR = new AudienciaRealtimeGrupo(true, false, false);
    private static final AudienciaRealtimeGrupo SIN_AMBITO = new AudienciaRealtimeGrupo(false, false, false);

    private final ReactorRealtimeAdapter realtimeAdapter = new ReactorRealtimeAdapter(new SimpleMeterRegistry());
    private final ResolverAudienciaRealtimeInputPort resolver = mock(ResolverAudienciaRealtimeInputPort.class);
    private final LocalSseRealtimeStreamGateway gateway = new LocalSseRealtimeStreamGateway(realtimeAdapter, resolver);

    private static RealtimeEvent eventoDelGrupo() {
        return RealtimeEvent.of("ASISTENCIAS_SESION_ACTUALIZADAS", Map.of("grupo", GRUPO.toString()));
    }

    @Test
    void el_tope_por_defecto_es_diez_conexiones_por_usuario() {
        assertEquals(10, LocalSseRealtimeStreamGateway.MAXIMO_CONEXIONES_POR_USUARIO_DEFECTO);
    }

    @Test
    void al_superar_el_tope_responde_429_rtm_001_y_al_cerrar_una_conexion_libera_su_cupo() {
        gateway.conMaximoConexionesPorUsuario(2);
        when(resolver.execute(new ResolverAudienciaRealtimeInputPort.Comando(USUARIO, GRUPO))).thenReturn(TITULAR);

        final Disposable primera = gateway.subscribe(USUARIO, GRUPO).subscribe();
        final Disposable segunda = gateway.subscribeUsuario(USUARIO, false).subscribe();

        final TooManyRequestsException exceso = assertThrows(TooManyRequestsException.class, () -> gateway.subscribe(USUARIO, GRUPO));
        assertEquals(MensajeUsuarioErrorCode.RTM_001.code(), exceso.getCode());
        assertEquals(ErrorKind.TOO_MANY_REQUESTS, MensajeUsuarioErrorCode.RTM_001.kind());
        assertThrows(TooManyRequestsException.class, () -> gateway.subscribeUsuario(USUARIO, false));
        assertEquals(2, gateway.conexionesActivas(USUARIO));

        // Otro usuario tiene su propio cupo
        gateway.subscribeUsuario(OTRO_USUARIO, false).subscribe().dispose();

        primera.dispose();
        assertEquals(1, gateway.conexionesActivas(USUARIO));
        final Disposable tercera = gateway.subscribe(USUARIO, GRUPO).subscribe();
        assertEquals(2, gateway.conexionesActivas(USUARIO));
        segunda.dispose();
        tercera.dispose();
        assertEquals(0, gateway.conexionesActivas(USUARIO));
        assertEquals(0, gateway.conexionesActivas(OTRO_USUARIO));
    }

    @Test
    void un_403_al_suscribir_no_consume_cupo() {
        gateway.conMaximoConexionesPorUsuario(1);
        when(resolver.execute(new ResolverAudienciaRealtimeInputPort.Comando(USUARIO, GRUPO))).thenReturn(SIN_AMBITO);

        assertThrows(ForbiddenException.class, () -> gateway.subscribe(USUARIO, GRUPO));
        assertThrows(ForbiddenException.class, () -> gateway.subscribe(USUARIO, GRUPO));
        assertEquals(0, gateway.conexionesActivas(USUARIO));
    }

    @Test
    void un_flujo_que_nunca_se_suscribe_no_retiene_el_cupo_para_siempre_si_se_cancela() {
        gateway.conMaximoConexionesPorUsuario(1);
        final Flux<RealtimeEventResponse> flujo = gateway.subscribeUsuario(USUARIO, false);
        assertEquals(1, gateway.conexionesActivas(USUARIO));
        StepVerifier.create(flujo).thenCancel().verify(Duration.ofSeconds(2));
        assertEquals(0, gateway.conexionesActivas(USUARIO));
    }

    @Test
    void el_tope_debe_ser_positivo() {
        assertThrows(IllegalArgumentException.class, () -> gateway.conMaximoConexionesPorUsuario(0));
    }

    @Test
    void con_el_ambito_vigente_no_vuelve_a_consultar_la_base() {
        final AtomicLong reloj = new AtomicLong(0L);
        gateway.usarRelojNanos(reloj::get);
        when(resolver.execute(new ResolverAudienciaRealtimeInputPort.Comando(USUARIO, GRUPO))).thenReturn(TITULAR);

        StepVerifier.create(gateway.subscribe(USUARIO, GRUPO))
                .then(() -> realtimeAdapter.publish(eventoDelGrupo()))
                .assertNext(r -> assertEquals(GRUPO.toString(), r.payload().get("grupo")))
                .then(() -> {
                    reloj.set(LocalSseRealtimeStreamGateway.VIGENCIA_AMBITO.toNanos() - 1);
                    realtimeAdapter.publish(eventoDelGrupo());
                })
                .assertNext(r -> assertEquals(GRUPO.toString(), r.payload().get("grupo")))
                .thenCancel()
                .verify(Duration.ofSeconds(2));

        verify(resolver, times(1)).execute(new ResolverAudienciaRealtimeInputPort.Comando(USUARIO, GRUPO));
    }

    @Test
    void vencida_la_vigencia_revalida_y_si_conserva_el_ambito_sigue_entregando() {
        final AtomicLong reloj = new AtomicLong(0L);
        gateway.usarRelojNanos(reloj::get);
        when(resolver.execute(new ResolverAudienciaRealtimeInputPort.Comando(USUARIO, GRUPO))).thenReturn(TITULAR);

        StepVerifier.create(gateway.subscribe(USUARIO, GRUPO))
                .then(() -> {
                    reloj.set(LocalSseRealtimeStreamGateway.VIGENCIA_AMBITO.toNanos() + 1);
                    realtimeAdapter.publish(eventoDelGrupo());
                })
                .assertNext(r -> assertEquals(GRUPO.toString(), r.payload().get("grupo")))
                .thenCancel()
                .verify(Duration.ofSeconds(2));

        verify(resolver, times(2)).execute(new ResolverAudienciaRealtimeInputPort.Comando(USUARIO, GRUPO));
    }

    @Test
    void vencida_la_vigencia_si_perdio_el_ambito_cierra_el_stream_sin_entregar_y_libera_el_cupo() {
        final AtomicLong reloj = new AtomicLong(0L);
        gateway.usarRelojNanos(reloj::get);
        when(resolver.execute(new ResolverAudienciaRealtimeInputPort.Comando(USUARIO, GRUPO))).thenReturn(TITULAR, SIN_AMBITO);

        StepVerifier.create(gateway.subscribe(USUARIO, GRUPO))
                .then(() -> {
                    reloj.set(LocalSseRealtimeStreamGateway.VIGENCIA_AMBITO.toNanos() + 1);
                    realtimeAdapter.publish(eventoDelGrupo());
                })
                .expectComplete()
                .verify(Duration.ofSeconds(2));

        assertEquals(0, conexionesActivasAlLiberarse());
    }

    @Test
    void si_la_revalidacion_falla_cierra_el_stream_para_que_el_cliente_reconecte() {
        final AtomicLong reloj = new AtomicLong(0L);
        gateway.usarRelojNanos(reloj::get);
        when(resolver.execute(new ResolverAudienciaRealtimeInputPort.Comando(USUARIO, GRUPO)))
                .thenReturn(TITULAR)
                .thenThrow(new IllegalStateException("BD caida"));

        StepVerifier.create(gateway.subscribe(USUARIO, GRUPO))
                .then(() -> {
                    reloj.set(LocalSseRealtimeStreamGateway.VIGENCIA_AMBITO.toNanos() + 1);
                    realtimeAdapter.publish(eventoDelGrupo());
                })
                .expectComplete()
                .verify(Duration.ofSeconds(2));
        assertEquals(0, conexionesActivasAlLiberarse());
    }

    /** E2E P3 (Ola 3): un stream armado y abortado antes de suscribirse no deja el cupo tomado. */
    @Test
    void un_stream_que_nunca_se_suscribe_libera_su_cupo_pasado_el_tiempo_de_gracia() throws InterruptedException {
        gateway.conGraciaSinSuscribir(50).conMaximoConexionesPorUsuario(2);
        when(resolver.execute(new ResolverAudienciaRealtimeInputPort.Comando(USUARIO, GRUPO))).thenReturn(TITULAR);

        gateway.subscribe(USUARIO, GRUPO);
        gateway.subscribe(USUARIO, GRUPO);
        assertEquals(2, gateway.conexionesActivas(USUARIO));

        final long limite = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (gateway.conexionesActivas(USUARIO) > 0 && System.nanoTime() < limite) {
            Thread.sleep(20);
        }
        assertEquals(0, gateway.conexionesActivas(USUARIO));
    }

    @Test
    void un_stream_suscrito_no_se_libera_por_el_tiempo_de_gracia_y_se_libera_una_sola_vez_al_cerrar() throws InterruptedException {
        gateway.conGraciaSinSuscribir(50);
        when(resolver.execute(new ResolverAudienciaRealtimeInputPort.Comando(USUARIO, GRUPO))).thenReturn(TITULAR);

        final Disposable activa = gateway.subscribe(USUARIO, GRUPO).subscribe();
        Thread.sleep(300);
        assertEquals(1, gateway.conexionesActivas(USUARIO));
        activa.dispose();
        assertEquals(0, gateway.conexionesActivas(USUARIO));
    }

    /**
     * El stream entrega en boundedElastic y el cupo se libera en doFinally, que corre despues de que onComplete llega a
     * StepVerifier; el hilo de la prueba puede leer el contador antes. Se espera como mucho 2 s a que baje.
     */
    private int conexionesActivasAlLiberarse() {
        final long limite = System.nanoTime() + Duration.ofSeconds(2).toNanos();
        while (gateway.conexionesActivas(USUARIO) != 0 && System.nanoTime() < limite) {
            Thread.onSpinWait();
        }
        return gateway.conexionesActivas(USUARIO);
    }
}
