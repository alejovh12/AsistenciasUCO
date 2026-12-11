package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse.localsse;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.business.TooManyRequestsException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.realtime.resolveraudiencia.AudienciaRealtimeGrupo;
import co.edu.uco.asistenciasuco.application.features.realtime.resolveraudiencia.primaryports.ResolverAudienciaRealtimeInputPort;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeEvent;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse.RealtimeAudienciaPolicy;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse.RealtimeAudienciaPolicy.Audiencia;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse.contract.RealtimeStreamGateway;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.realtime.sse.response.RealtimeEventResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.realtime.localsse.ReactorRealtimeAdapter;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.EnumSet;
import java.util.Map;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * Bridge interno entre el controller SSE y el adapter local seleccionado por el Composition Root.
 *
 * <p>No se autoregistra con Spring. {@code LocalSseRealtimeAdapterConfiguration} crea esta
 * implementacion solamente cuando el provider realtime es {@code local-sse}.</p>
 *
 * <p>Autorizacion y scope por grupo (CULM-001 C.1, F-TRX-006, DEC-022 §1): las audiencias del usuario sobre {@code grupoId}
 * (docente titular, estudiante activo, ambito de lectura de coordinador, decano o administrador) se resuelven UNA vez, en la DB, al
 * establecer la suscripcion (instantanea) y antes de construir el {@link Flux}; sin ninguna audiencia responde 403. Despues, el stream
 * se filtra EN MEMORIA: solo eventos cuyo {@code payload.grupo} coincide con el grupo solicitado y que
 * {@link RealtimeAudienciaPolicy#entrega} autoriza para las audiencias del suscriptor y los destinatarios del evento.</p>
 *
 * <p>TD-104: las audiencias del canal del grupo se recuerdan {@link #VIGENCIA_AMBITO}; vencida la vigencia, el siguiente evento
 * del grupo las vuelve a resolver y, si el usuario ya no tiene ninguna (o la consulta falla), el stream se cierra: el cliente
 * reconecta y la nueva suscripcion responde 403 si perdio el acceso. Cada usuario puede tener a lo sumo
 * {@code maximoConexionesPorUsuario} streams abiertos entre los dos canales; el siguiente recibe 429 ({@code RTM_001}).</p>
 */
public final class LocalSseRealtimeStreamGateway implements RealtimeStreamGateway {

    private static final Logger LOGGER = LoggerFactory.getLogger(LocalSseRealtimeStreamGateway.class);

    /**
     * REDIS-001 (TD-084): tipos que el canal del usuario entrega por ambito sobre el grupo del evento (contador de
     * solicitudes de sesion del menu). Solo a titular o ambito: los estudiantes los reciben en el canal del grupo.
     */
    static final Set<String> TIPOS_CANAL_USUARIO_POR_GRUPO =
            Set.of("SESION_SOLICITUD_CREADA", "SESION_SOLICITUD_RECHAZADA", "SESION_MANUAL_CREADA");
    private static final Set<Audiencia> AUDIENCIAS_CANAL_USUARIO = EnumSet.of(Audiencia.DOCENTE_TITULAR, Audiencia.AMBITO_GRUPO);
    private static final String ROL_ESTUDIANTE = "ROLE_ESTUDIANTE";
    /**
     * Code review 2026-11-26: el ambito resuelto para un grupo en el canal del usuario se recuerda solo este tiempo; asi un
     * usuario que pierde el ambito deja de recibir los eventos de ese grupo sin tener que reconectarse.
     */
    static final Duration VIGENCIA_AMBITO = Duration.ofSeconds(60);
    /** Maximo de grupos recordados por conexion (al superarlo se olvidan todos y se vuelven a resolver). */
    static final int MAXIMO_AMBITOS_POR_CONEXION = 256;
    /** TD-104: streams abiertos por usuario entre el canal del grupo y el del usuario (app.adapters.realtime.max-conexiones-por-usuario). */
    public static final int MAXIMO_CONEXIONES_POR_USUARIO_DEFECTO = 10;

    private record AmbitoRecordado(Set<Audiencia> audiencias, long venceNanos) {
    }

    private final ReactorRealtimeAdapter realtimeAdapter;
    private final ResolverAudienciaRealtimeInputPort resolverAudiencia;
    private final RealtimeAudienciaPolicy audienciaPolicy;
    private final RealtimePublisherPort publicador;
    private LongSupplier relojNanos = System::nanoTime;
    private final Map<UUID, AtomicInteger> conexionesPorUsuario = new ConcurrentHashMap<>();
    static final long GRACIA_SIN_SUSCRIBIR_MS_DEFECTO = 30_000L;
    private volatile long graciaSinSuscribirMs = GRACIA_SIN_SUSCRIBIR_MS_DEFECTO;
    private int maximoConexionesPorUsuario = MAXIMO_CONEXIONES_POR_USUARIO_DEFECTO;
    private MeterRegistry metricas;

    /** Canal del grupo ({@code /realtime/stream}) y del usuario ({@code /realtime/stream/usuario}) como etiqueta de las metricas. */
    static final String CANAL_GRUPO = "grupo";
    static final String CANAL_USUARIO = "usuario";
    /** TD-018/TD-050: conexiones SSE abiertas y cerradas por canal y motivo de cierre. */
    static final String METRICA_CONEXIONES_ABIERTAS = "realtime.connections.opened";
    static final String METRICA_CONEXIONES_CERRADAS = "realtime.connections.closed";
    static final String METRICA_CONEXIONES_RECHAZADAS = "realtime.connections.rejected";
    /** TD-050: tiempo desde que el evento se publico ({@code occurredAt}) hasta que se entrega al flujo SSE del cliente. */
    static final String METRICA_LATENCIA_ENTREGA = "realtime.event.delivery.latency";

    public LocalSseRealtimeStreamGateway(
            final ReactorRealtimeAdapter realtimeAdapter,
            final ResolverAudienciaRealtimeInputPort resolverAudiencia
    ) {
        this(realtimeAdapter, resolverAudiencia, RealtimeAudienciaPolicy.porDefecto());
    }

    public LocalSseRealtimeStreamGateway(
            final ReactorRealtimeAdapter realtimeAdapter,
            final ResolverAudienciaRealtimeInputPort resolverAudiencia,
            final RealtimeAudienciaPolicy audienciaPolicy
    ) {
        this(realtimeAdapter, resolverAudiencia, audienciaPolicy, (RealtimePublisherPort) realtimeAdapter);
    }

    private LocalSseRealtimeStreamGateway(
            final ReactorRealtimeAdapter realtimeAdapter,
            final ResolverAudienciaRealtimeInputPort resolverAudiencia,
            final RealtimeAudienciaPolicy audienciaPolicy,
            final RealtimePublisherPort publicador
    ) {
        this.realtimeAdapter = Objects.requireNonNull(realtimeAdapter, "ReactorRealtimeAdapter es requerido.");
        this.resolverAudiencia = Objects.requireNonNull(resolverAudiencia, "ResolverAudienciaRealtimeInputPort es requerido.");
        this.audienciaPolicy = Objects.requireNonNull(audienciaPolicy, "RealtimeAudienciaPolicy es requerida.");
        this.publicador = Objects.requireNonNull(publicador, "RealtimePublisherPort es requerido.");
    }

    /**
     * REDIS-001: con el relevo Redis, {@link #emit} publica por el relevo para que el evento llegue a todas las replicas;
     * la suscripcion sigue leyendo del sink local de esta replica.
     */
    public static LocalSseRealtimeStreamGateway conRelevo(
            final ReactorRealtimeAdapter realtimeAdapter,
            final ResolverAudienciaRealtimeInputPort resolverAudiencia,
            final RealtimePublisherPort publicador
    ) {
        return new LocalSseRealtimeStreamGateway(realtimeAdapter, resolverAudiencia, RealtimeAudienciaPolicy.porDefecto(), publicador);
    }

    /** TD-104: fija el tope de streams abiertos por usuario (entre ambos canales). */
    public LocalSseRealtimeStreamGateway conMaximoConexionesPorUsuario(final int maximo) {
        if (maximo < 1) {
            throw new IllegalArgumentException("El maximo de conexiones realtime por usuario debe ser positivo.");
        }
        this.maximoConexionesPorUsuario = maximo;
        return this;
    }

    /**
     * TD-018/TD-050: activa las metricas de diagnostico (conexiones abiertas, cerradas y rechazadas por canal, y latencia de
     * entrega de eventos). Sin registro las pruebas y el uso minimo siguen funcionando sin metricas.
     */
    public LocalSseRealtimeStreamGateway conMetricas(final MeterRegistry registro) {
        this.metricas = Objects.requireNonNull(registro, "El registro de metricas es obligatorio.");
        return this;
    }

    @Override
    public Flux<RealtimeEventResponse> subscribe(final UUID usuarioId, final UUID grupoId) {
        Objects.requireNonNull(usuarioId, "El usuario autenticado es obligatorio para suscribirse a realtime.");
        Objects.requireNonNull(grupoId, "El grupoId es obligatorio para suscribirse a realtime.");
        final Set<Audiencia> delSuscriptor = audienciasDelGrupo(resolverAudiencia.execute(new ResolverAudienciaRealtimeInputPort.Comando(usuarioId, grupoId)));
        if (delSuscriptor.isEmpty()) {
            throw new ForbiddenException(MensajeUsuarioErrorCode.ACC_APP_017);
        }
        final AtomicReference<AmbitoRecordado> vigente =
                new AtomicReference<>(new AmbitoRecordado(delSuscriptor, relojNanos.getAsLong() + VIGENCIA_AMBITO.toNanos()));
        final String grupoIdTexto = grupoId.toString();
        return conCupo(usuarioId, CANAL_GRUPO, realtimeAdapter.events()
                .filter(event -> grupoIdTexto.equals(event.payload().get("grupo")))
                .publishOn(Schedulers.boundedElastic())
                .takeWhile(event -> !audienciasVigentes(usuarioId, grupoId, vigente).isEmpty())
                .filter(event -> audienciaPolicy.entrega(event.type(), vigente.get().audiencias(), usuarioId, event.destinatariosUsuario()))
                .doOnNext(event -> registrarLatencia(CANAL_GRUPO, event))
                .map(RealtimeEventResponse::from));
    }

    private static Set<Audiencia> audienciasDelGrupo(final AudienciaRealtimeGrupo audiencia) {
        final Set<Audiencia> resultado = EnumSet.noneOf(Audiencia.class);
        if (audiencia == null) {
            return resultado;
        }
        if (audiencia.docenteTitular()) {
            resultado.add(Audiencia.DOCENTE_TITULAR);
        }
        if (audiencia.estudianteGrupo()) {
            resultado.add(Audiencia.ESTUDIANTE_GRUPO);
        }
        if (audiencia.ambitoGrupo()) {
            resultado.add(Audiencia.AMBITO_GRUPO);
        }
        return resultado;
    }

    /** TD-104: audiencias vigentes del canal del grupo; vencida la vigencia, las vuelve a resolver (vacio si falla). */
    private Set<Audiencia> audienciasVigentes(final UUID usuarioId, final UUID grupoId, final AtomicReference<AmbitoRecordado> vigente) {
        final long ahora = relojNanos.getAsLong();
        final AmbitoRecordado recordado = vigente.get();
        if (ahora - recordado.venceNanos() < 0) {
            return recordado.audiencias();
        }
        final Set<Audiencia> resueltas = resolverEnHiloPropio(usuarioId, grupoId, LocalSseRealtimeStreamGateway::audienciasDelGrupo, "canal del grupo");
        final Set<Audiencia> audiencias = resueltas == null ? EnumSet.noneOf(Audiencia.class) : resueltas;
        vigente.set(new AmbitoRecordado(audiencias, ahora + VIGENCIA_AMBITO.toNanos()));
        return audiencias;
    }

    /**
     * Resuelve las audiencias fuera del hilo del request: la consulta de ambito exige un correlationId, asi que lleva uno
     * propio y lo retira al terminar para no dejarlo en un hilo reutilizado. Si falla devuelve {@code null}.
     */
    private Set<Audiencia> resolverEnHiloPropio(final UUID usuarioId, final UUID grupo,
                                                final Function<AudienciaRealtimeGrupo, Set<Audiencia>> traducir,
                                                final String canal) {
        final boolean correlacionPropia = CorrelationIdContext.get() == null;
        if (correlacionPropia) {
            CorrelationIdContext.set(UUID.randomUUID());
        }
        try {
            return traducir.apply(resolverAudiencia.execute(new ResolverAudienciaRealtimeInputPort.Comando(usuarioId, grupo)));
        } catch (final RuntimeException exception) {
            LOGGER.warn("No se pudo resolver el ambito realtime del usuario sobre el grupo ({}). causa={}",
                    canal, exception.getClass().getSimpleName());
            return null;
        } finally {
            if (correlacionPropia) {
                CorrelationIdContext.clear();
            }
        }
    }

    /** TD-104: toma un cupo del usuario (429 RTM_001 si ya tiene el maximo) y lo devuelve al terminar o cancelar el stream. */
    private Flux<RealtimeEventResponse> conCupo(final UUID usuarioId, final String canal, final Flux<RealtimeEventResponse> flujo) {
        final AtomicInteger abiertas = conexionesPorUsuario.computeIfAbsent(usuarioId, id -> new AtomicInteger());
        if (abiertas.incrementAndGet() > maximoConexionesPorUsuario) {
            liberarCupo(usuarioId, abiertas);
            contar(METRICA_CONEXIONES_RECHAZADAS, canal, null);
            throw new TooManyRequestsException(MensajeUsuarioErrorCode.RTM_001);
        }
        // E2E P3 (Ola 3 «para revisar»): el cupo se reserva al armar el stream; si el cliente aborta antes de que Spring lo suscriba, el
        // doFinally nunca corre y el cupo quedaba tomado (salia RTM_001 con 8 pestañas). Se libera una sola vez: al terminar el
        // stream o, si nunca llega a suscribirse, pasado el tiempo de gracia.
        final AtomicBoolean liberado = new AtomicBoolean();
        final AtomicBoolean suscrito = new AtomicBoolean();
        final Runnable liberar = () -> {
            if (liberado.compareAndSet(false, true)) {
                liberarCupo(usuarioId, abiertas);
            }
        };
        Schedulers.parallel().schedule(() -> {
            if (!suscrito.get()) {
                liberar.run();
            }
        }, graciaSinSuscribirMs, TimeUnit.MILLISECONDS);
        return flujo
                .doOnSubscribe(senal -> {
                    suscrito.set(true);
                    contar(METRICA_CONEXIONES_ABIERTAS, canal, null);
                })
                .doFinally(senal -> {
                    contar(METRICA_CONEXIONES_CERRADAS, canal, senal.name().toLowerCase(java.util.Locale.ROOT));
                    liberar.run();
                });
    }

    private void contar(final String metrica, final String canal, final String motivo) {
        if (metricas == null) {
            return;
        }
        final Counter.Builder contador = Counter.builder(metrica)
                .description("Conexiones SSE del canal realtime (apertura, cierre con su motivo o rechazo por el tope por usuario).")
                .tag("canal", canal);
        if (motivo != null) {
            contador.tag("motivo", motivo);
        }
        contador.register(metricas).increment();
    }

    private void registrarLatencia(final String canal, final RealtimeEvent evento) {
        if (metricas == null || evento.occurredAt() == null) {
            return;
        }
        final Duration espera = Duration.between(evento.occurredAt(), Instant.now());
        Timer.builder(METRICA_LATENCIA_ENTREGA)
                .description("Tiempo entre la publicacion de un evento realtime y su entrega al flujo SSE de un cliente.")
                .tag("canal", canal)
                .publishPercentileHistogram()
                .register(metricas)
                .record(espera.isNegative() ? Duration.ZERO : espera);
    }

    /** Pruebas: tiempo de gracia (ms) antes de liberar el cupo de un stream que nunca se suscribio. */
    LocalSseRealtimeStreamGateway conGraciaSinSuscribir(final long milisegundos) {
        this.graciaSinSuscribirMs = milisegundos;
        return this;
    }

    private void liberarCupo(final UUID usuarioId, final AtomicInteger abiertas) {
        if (abiertas.decrementAndGet() <= 0) {
            conexionesPorUsuario.remove(usuarioId, abiertas);
        }
    }

    /** Streams abiertos del usuario (diagnostico y pruebas). */
    int conexionesActivas(final UUID usuarioId) {
        final AtomicInteger abiertas = conexionesPorUsuario.get(usuarioId);
        return abiertas == null ? 0 : Math.max(0, abiertas.get());
    }

    @Override
    public Flux<RealtimeEventResponse> subscribeUsuario(final UUID usuarioId) {
        return subscribeUsuario(usuarioId, !soloEstudiante(SecurityContextHolder.getContext().getAuthentication()));
    }

    /**
     * {@code porGrupo=false} (usuario que solo es estudiante) evita consultar ambitos: solo recibe lo que le llega como
     * destinatario. La consulta de ambito corre fuera del hilo que publica el evento y se recuerda por grupo durante
     * {@link #VIGENCIA_AMBITO}; si falla, ese evento no se entrega y se reintenta con el siguiente.
     */
    Flux<RealtimeEventResponse> subscribeUsuario(final UUID usuarioId, final boolean porGrupo) {
        Objects.requireNonNull(usuarioId, "El usuario autenticado es obligatorio para suscribirse a realtime.");
        final Map<UUID, AmbitoRecordado> ambitos = new ConcurrentHashMap<>();
        return conCupo(usuarioId, CANAL_USUARIO, realtimeAdapter.events()
                .filter(event -> esDestinatario(event, usuarioId) || (porGrupo && grupoParaCanalUsuario(event) != null))
                .publishOn(Schedulers.boundedElastic())
                .filter(event -> esDestinatario(event, usuarioId) || entregaPorGrupo(event, usuarioId, ambitos))
                .doOnNext(event -> registrarLatencia(CANAL_USUARIO, event))
                .map(RealtimeEventResponse::from));
    }

    private boolean esDestinatario(final RealtimeEvent event, final UUID usuarioId) {
        return event.destinatariosUsuario().contains(usuarioId) && audienciaPolicy.entregaA(event.type(), Audiencia.DESTINATARIO);
    }

    private static UUID grupoParaCanalUsuario(final RealtimeEvent event) {
        if (!TIPOS_CANAL_USUARIO_POR_GRUPO.contains(event.type())) {
            return null;
        }
        final Object grupo = event.payload().get("grupo");
        if (grupo == null) {
            return null;
        }
        try {
            return UUID.fromString(grupo.toString());
        } catch (final IllegalArgumentException exception) {
            return null;
        }
    }

    private boolean entregaPorGrupo(final RealtimeEvent event, final UUID usuarioId, final Map<UUID, AmbitoRecordado> ambitos) {
        final UUID grupo = grupoParaCanalUsuario(event);
        if (grupo == null) {
            return false;
        }
        final long ahora = relojNanos.getAsLong();
        final AmbitoRecordado recordado = ambitos.get(grupo);
        final Set<Audiencia> delSuscriptor;
        if (recordado != null && ahora - recordado.venceNanos() < 0) {
            delSuscriptor = recordado.audiencias();
        } else {
            delSuscriptor = resolverEnHiloPropio(usuarioId, grupo, LocalSseRealtimeStreamGateway::audienciasCanalUsuario, "canal del usuario");
            if (delSuscriptor == null) {
                // evento no entregado; se reintenta con el siguiente (sin recordar el fallo)
                return false;
            }
            if (ambitos.size() >= MAXIMO_AMBITOS_POR_CONEXION) {
                ambitos.clear();
            }
            ambitos.put(grupo, new AmbitoRecordado(delSuscriptor, ahora + VIGENCIA_AMBITO.toNanos()));
        }
        return !delSuscriptor.isEmpty() && audienciaPolicy.entrega(event.type(), delSuscriptor, usuarioId, event.destinatariosUsuario());
    }

    private static Set<Audiencia> audienciasCanalUsuario(final AudienciaRealtimeGrupo audiencia) {
        final Set<Audiencia> resultado = EnumSet.noneOf(Audiencia.class);
        if (audiencia != null && audiencia.docenteTitular()) {
            resultado.add(Audiencia.DOCENTE_TITULAR);
        }
        if (audiencia != null && audiencia.ambitoGrupo()) {
            resultado.add(Audiencia.AMBITO_GRUPO);
        }
        resultado.retainAll(AUDIENCIAS_CANAL_USUARIO);
        return resultado;
    }

    /** true solo si la autenticacion trae roles y todos son ESTUDIANTE; sin roles conocidos se resuelve por ambito (correcto, mas consultas). */
    static boolean soloEstudiante(final Authentication autenticacion) {
        if (autenticacion == null || autenticacion.getAuthorities() == null || autenticacion.getAuthorities().isEmpty()) {
            return false;
        }
        for (final GrantedAuthority autoridad : autenticacion.getAuthorities()) {
            if (!ROL_ESTUDIANTE.equals(autoridad.getAuthority())) {
                return false;
            }
        }
        return true;
    }

    /** Solo para pruebas: reloj monotono en nanosegundos que decide el vencimiento del ambito recordado. */
    void usarRelojNanos(final LongSupplier reloj) {
        this.relojNanos = Objects.requireNonNull(reloj, "El reloj es obligatorio.");
    }

    @Override
    public int activeSubscribersCount() {
        return realtimeAdapter.activeSubscribersCount();
    }

    @Override
    public void emit(final String type, final Map<String, Object> payload) {
        publicador.publish(RealtimeEvent.of(type, payload));
    }
}
