package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.security;

import co.edu.uco.asistenciasuco.application.secondaryports.security.BloqueoIntentosFallidosPort;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * E2E-C (H-41): {@link BloqueoIntentosFallidosPort} en memoria y por instancia, como el limite por IP de la matricula por QR
 * ({@code MatriculaQrRateLimitFilter}). La ventana llega en cada llamada (es un parametro que el administrador puede cambiar sin
 * reiniciar). La memoria esta acotada: al superar {@code maxClaves} se desaloja la clave menos recientemente usada.
 */
public final class VentanaDeslizanteBloqueoIntentosAdapter implements BloqueoIntentosFallidosPort {

    private final int maxClaves;
    private final Clock clock;
    private final Map<String, Deque<Instant>> fallos = new LinkedHashMap<>(16, 0.75f, true);

    public VentanaDeslizanteBloqueoIntentosAdapter(final int maxClaves, final Clock clock) {
        if (maxClaves < 1) {
            throw new IllegalArgumentException("El maximo de claves del bloqueo debe ser al menos 1.");
        }
        this.maxClaves = maxClaves;
        this.clock = Objects.requireNonNull(clock, "Clock es obligatorio.");
    }

    @Override
    public synchronized long segundosDeBloqueo(final String clave, final int maximoFallos, final Duration ventana) {
        final int maximo = Math.max(1, maximoFallos);
        final Deque<Instant> registrados = fallos.get(normalizar(clave));
        if (registrados == null) {
            return 0L;
        }
        final Instant ahora = clock.instant();
        podar(registrados, ahora.minus(ventana));
        if (registrados.size() < maximo) {
            return 0L;
        }
        // El bloqueo termina cuando el fallo que deja la cuenta en "maximo" sale de la ventana.
        final Instant liberador = registrados.stream().skip((long) registrados.size() - maximo).findFirst().orElseThrow();
        final long milisegundos = Duration.between(ahora, liberador.plus(ventana)).toMillis();
        return Math.max(1L, (milisegundos + 999L) / 1000L);
    }

    @Override
    public synchronized void registrarFallo(final String clave, final Duration ventana) {
        final Instant ahora = clock.instant();
        final Deque<Instant> registrados = fallos.computeIfAbsent(normalizar(clave), k -> new ArrayDeque<>());
        podar(registrados, ahora.minus(ventana));
        registrados.addLast(ahora);
        while (fallos.size() > maxClaves) {
            fallos.remove(fallos.keySet().iterator().next());
        }
    }

    private static String normalizar(final String clave) {
        return clave == null ? "desconocida" : clave;
    }

    private static void podar(final Deque<Instant> registrados, final Instant desde) {
        while (!registrados.isEmpty() && !registrados.peekFirst().isAfter(desde)) {
            registrados.pollFirst();
        }
    }
}
