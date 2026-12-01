package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** E2E-C (H-41): contador en memoria de intentos fallidos con ventana deslizante recibida en cada llamada. */
class VentanaDeslizanteBloqueoIntentosAdapterTest {

    private static final Duration VENTANA = Duration.ofMinutes(15);

    private final AtomicReference<Instant> ahora = new AtomicReference<>(Instant.parse("2026-12-01T10:00:00Z"));
    private final Clock reloj = new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(final ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora.get();
        }
    };

    @Test
    void una_clave_sin_fallos_o_desconocida_no_esta_bloqueada_y_no_crea_estado() {
        final var adapter = new VentanaDeslizanteBloqueoIntentosAdapter(10, reloj);

        assertEquals(0L, adapter.segundosDeBloqueo("a", 5, VENTANA));
        assertEquals(0L, adapter.segundosDeBloqueo(null, 5, VENTANA));
    }

    @Test
    void con_menos_fallos_que_el_maximo_no_bloquea_y_con_el_maximo_si() {
        final var adapter = new VentanaDeslizanteBloqueoIntentosAdapter(10, reloj);
        for (int i = 0; i < 4; i++) {
            adapter.registrarFallo("a", VENTANA);
        }
        assertEquals(0L, adapter.segundosDeBloqueo("a", 5, VENTANA));

        adapter.registrarFallo("a", VENTANA);

        assertEquals(900L, adapter.segundosDeBloqueo("a", 5, VENTANA));
    }

    @Test
    void la_espera_se_redondea_hacia_arriba_y_vence_cuando_sale_el_fallo_liberador() {
        final var adapter = new VentanaDeslizanteBloqueoIntentosAdapter(10, reloj);
        adapter.registrarFallo("a", VENTANA);
        ahora.set(ahora.get().plusMillis(400));
        adapter.registrarFallo("a", VENTANA);

        ahora.set(ahora.get().plusMillis(100));
        // maximo 2: libera el primero (hace 500 ms): faltan 899,5 s -> 900 s
        assertEquals(900L, adapter.segundosDeBloqueo("a", 2, VENTANA));

        ahora.set(Instant.parse("2026-12-01T10:14:59.900Z"));
        assertEquals(1L, adapter.segundosDeBloqueo("a", 2, VENTANA));

        // a las 10:15:00 el primer fallo sale de la ventana: queda uno solo y ya no hay bloqueo
        ahora.set(Instant.parse("2026-12-01T10:15:00Z"));
        assertEquals(0L, adapter.segundosDeBloqueo("a", 2, VENTANA));
    }

    @Test
    void con_mas_fallos_que_el_maximo_libera_el_que_deja_la_cuenta_en_el_maximo() {
        final var adapter = new VentanaDeslizanteBloqueoIntentosAdapter(10, reloj);
        for (int i = 0; i < 4; i++) {
            adapter.registrarFallo("a", VENTANA);
            ahora.set(ahora.get().plusSeconds(10));
        }

        // maximo 2 con 4 fallos: hay que esperar a que salgan 3; el tercero (hace 20 s) es el liberador
        assertEquals(880L, adapter.segundosDeBloqueo("a", 2, VENTANA));
    }

    @Test
    void la_ventana_la_define_cada_llamada() {
        final var adapter = new VentanaDeslizanteBloqueoIntentosAdapter(10, reloj);
        adapter.registrarFallo("a", VENTANA);

        assertEquals(60L, adapter.segundosDeBloqueo("a", 1, Duration.ofMinutes(1)));
        ahora.set(ahora.get().plusSeconds(61));
        assertEquals(0L, adapter.segundosDeBloqueo("a", 1, Duration.ofMinutes(1)));
    }

    @Test
    void la_memoria_esta_acotada_y_se_desaloja_la_clave_menos_reciente() {
        final var adapter = new VentanaDeslizanteBloqueoIntentosAdapter(2, reloj);
        adapter.registrarFallo("a", VENTANA);
        adapter.registrarFallo("b", VENTANA);
        adapter.registrarFallo("c", VENTANA);

        assertEquals(0L, adapter.segundosDeBloqueo("a", 1, VENTANA));
        assertEquals(900L, adapter.segundosDeBloqueo("b", 1, VENTANA));
        assertEquals(900L, adapter.segundosDeBloqueo("c", 1, VENTANA));
    }

    @Test
    void los_argumentos_invalidos_se_rechazan() {
        assertThrows(IllegalArgumentException.class, () -> new VentanaDeslizanteBloqueoIntentosAdapter(0, reloj));
        assertThrows(NullPointerException.class, () -> new VentanaDeslizanteBloqueoIntentosAdapter(1, null));
    }
}
