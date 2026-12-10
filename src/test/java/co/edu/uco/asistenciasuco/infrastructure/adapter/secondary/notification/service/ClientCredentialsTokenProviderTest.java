package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.notification.service;

import co.edu.uco.asistenciasuco.infrastructure.config.properties.providers.NotificacionesServiceProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TD-124: el backend se autentica ante el servicio con OAuth2 client-credentials (opcional; X-Api-Key sigue siendo el valor por defecto). */
class ClientCredentialsTokenProviderTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ServidorNotificacionesFalso emisor;
    private final AtomicLong reloj = new AtomicLong(1_000);

    @BeforeEach
    void preparar() throws Exception {
        emisor = new ServidorNotificacionesFalso();
    }

    @AfterEach
    void cerrar() {
        emisor.close();
    }

    private ClientCredentialsTokenProvider provider(final String scope) {
        return new ClientCredentialsTokenProvider(HttpClient.newHttpClient(), emisor.url() + "/token", "asistencias-backend",
                "secreto&raro", scope, Duration.ofSeconds(2), MAPPER, reloj::get);
    }

    @Test
    void pide_el_token_con_client_credentials_y_lo_reutiliza_hasta_poco_antes_de_vencer() {
        emisor.responder(200, "{\"access_token\":\"tok-1\",\"expires_in\":300}");
        final ClientCredentialsTokenProvider provider = provider("notificaciones");

        assertEquals("tok-1", provider.token());
        assertEquals("tok-1", provider.token());
        assertEquals(1, emisor.peticiones.size());
        final var peticion = emisor.peticiones.getFirst();
        assertEquals("POST", peticion.metodo());
        assertTrue(peticion.cabecera("Content-Type").startsWith("application/x-www-form-urlencoded"));
        assertEquals("grant_type=client_credentials&client_id=asistencias-backend&client_secret=secreto%26raro&scope=notificaciones",
                peticion.cuerpo());

        reloj.addAndGet(300 - ClientCredentialsTokenProvider.MARGEN_SEGUNDOS + 1);
        emisor.responder(200, "{\"access_token\":\"tok-2\",\"expires_in\":300}");
        assertEquals("tok-2", provider.token());
        assertEquals(2, emisor.peticiones.size());
    }

    @Test
    void sin_scope_no_lo_envia_y_sin_expires_in_usa_una_vigencia_corta() {
        emisor.responder(200, "{\"access_token\":\"tok\"}");
        final ClientCredentialsTokenProvider provider = provider("");

        assertEquals("tok", provider.token());
        assertFalse(emisor.peticiones.getFirst().cuerpo().contains("scope="));
        reloj.addAndGet(31);
        provider.token();
        assertEquals(2, emisor.peticiones.size());
    }

    @Test
    void un_emisor_que_rechaza_o_no_devuelve_token_es_reintentable() {
        emisor.responder(401, "{\"error\":\"invalid_client\"}");
        assertThrows(ServicioNotificacionesNoDisponibleException.class, () -> provider("").token());

        emisor.responder(200, "{\"expires_in\":60}");
        assertThrows(ServicioNotificacionesNoDisponibleException.class, () -> provider("").token());

        emisor.responder(200, "no es json");
        assertThrows(ServicioNotificacionesNoDisponibleException.class, () -> provider("").token());
    }

    @Test
    void un_emisor_caido_es_reintentable_y_las_credenciales_son_obligatorias() {
        final String url = emisor.url() + "/token";
        emisor.close();
        final ClientCredentialsTokenProvider caido = new ClientCredentialsTokenProvider(HttpClient.newHttpClient(), url, "c", "s", "",
                Duration.ofSeconds(1), MAPPER, reloj::get);
        assertThrows(ServicioNotificacionesNoDisponibleException.class, caido::token);

        assertThrows(IllegalArgumentException.class, () -> new ClientCredentialsTokenProvider(
                HttpClient.newHttpClient(), "", "c", "s", "", Duration.ofSeconds(1), MAPPER));
        assertThrows(IllegalArgumentException.class, () -> new ClientCredentialsTokenProvider(
                HttpClient.newHttpClient(), url, " ", "s", "", Duration.ofSeconds(1), MAPPER));
        assertThrows(IllegalArgumentException.class, () -> new ClientCredentialsTokenProvider(
                HttpClient.newHttpClient(), url, "c", null, "", Duration.ofSeconds(1), MAPPER));
    }

    @Test
    void el_cliente_en_modo_oauth2_envia_bearer_y_no_la_clave_de_api() {
        final ServidorNotificacionesFalso servicio;
        try {
            servicio = new ServidorNotificacionesFalso();
        } catch (final java.io.IOException exception) {
            throw new IllegalStateException(exception);
        }
        try {
            emisor.responder(200, "{\"access_token\":\"jwt-del-emisor\",\"expires_in\":300}");
            servicio.responder(202, "{\"id\":\"x\"}");
            final NotificacionesServiceProperties props = new NotificacionesServiceProperties(servicio.url(), "", Duration.ofSeconds(1),
                    Duration.ofSeconds(5), "asistencias", "es", false, "", "oauth2", emisor.url() + "/token", "c", "s", "");
            final ClientCredentialsTokenProvider tokens = provider("");
            final NotificacionesServiceClient cliente = new NotificacionesServiceClient(HttpClient.newHttpClient(), props,
                    CircuitBreaker.ofDefaults("prueba-oauth2"), MAPPER,
                    solicitud -> solicitud.header("Authorization", "Bearer " + tokens.token()));

            cliente.get("/api/v1/notificaciones", java.util.Map.of());

            assertEquals("Bearer jwt-del-emisor", servicio.peticiones.getFirst().cabecera("Authorization"));
            assertNull(servicio.peticiones.getFirst().cabecera("X-Api-Key"));
        } finally {
            servicio.close();
        }
    }

    @Test
    void la_configuracion_oauth2_exige_credenciales_y_el_modo_predeterminado_es_api_key() {
        final NotificacionesServiceProperties porDefecto = new NotificacionesServiceProperties(
                "http://servicio", "k", Duration.ofSeconds(1), Duration.ofSeconds(1), "a", "es", false, "");
        assertEquals("api-key", porDefecto.authMode());
        assertFalse(porDefecto.usaOauth2());
        assertFalse(porDefecto.toString().contains("secreto"));

        assertThrows(IllegalArgumentException.class, () -> new NotificacionesServiceProperties("http://servicio", "",
                Duration.ofSeconds(1), Duration.ofSeconds(1), "a", "es", false, "", "oauth2", "", "c", "s", ""));
        assertThrows(IllegalArgumentException.class, () -> new NotificacionesServiceProperties("http://servicio", "",
                Duration.ofSeconds(1), Duration.ofSeconds(1), "a", "es", false, "", "basic", "", "", "", ""));
        final NotificacionesServiceProperties oauth = new NotificacionesServiceProperties("http://servicio", "",
                Duration.ofSeconds(1), Duration.ofSeconds(1), "a", "es", false, "", " OAuth2 ", "https://kc/token", "c", "secreto-x", "s");
        assertTrue(oauth.usaOauth2());
        assertFalse(oauth.toString().contains("secreto-x"));
        // Sin URL del servicio no se exigen las credenciales (servicio no configurado).
        assertFalse(new NotificacionesServiceProperties("", "", Duration.ofSeconds(1), Duration.ofSeconds(1), "a", "es", false, "",
                "oauth2", "", "", "", "").configurado());
    }
}
