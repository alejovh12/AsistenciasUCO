package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error;

import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Recorrido acotado de una excepcion: ella, su cadena de causas y la cadena {@link SQLException#getNextException()}, sin repetir
 * instancias (ciclos) y con profundidad maxima, como {@code DatabaseUnavailableDetector.find}.
 */
public final class ThrowableChain {

    static final int PROFUNDIDAD_MAXIMA = 12;

    private ThrowableChain() {
    }

    public static List<Throwable> of(final Throwable raiz) {
        final List<Throwable> resultado = new ArrayList<>();
        final Set<Throwable> vistos = Collections.newSetFromMap(new IdentityHashMap<>());
        final Deque<Throwable> pendientes = new ArrayDeque<>();
        final Deque<Integer> niveles = new ArrayDeque<>();
        if (raiz != null) {
            pendientes.add(raiz);
            niveles.add(0);
        }
        while (!pendientes.isEmpty()) {
            final Throwable actual = pendientes.poll();
            final int nivel = niveles.poll();
            if (nivel >= PROFUNDIDAD_MAXIMA || !vistos.add(actual)) {
                continue;
            }
            resultado.add(actual);
            encolar(actual.getCause(), nivel + 1, pendientes, niveles);
            if (actual instanceof SQLException sql) {
                encolar(sql.getNextException(), nivel + 1, pendientes, niveles);
            }
        }
        return resultado;
    }

    private static void encolar(final Throwable siguiente, final int nivel, final Deque<Throwable> pendientes, final Deque<Integer> niveles) {
        if (siguiente != null) {
            pendientes.add(siguiente);
            niveles.add(nivel);
        }
    }
}
