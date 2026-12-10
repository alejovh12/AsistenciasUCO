package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.notification.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * TD-124: obtiene (y guarda en memoria hasta poco antes de que venza) el token de acceso OAuth2 de client-credentials con el que el
 * backend se autentica ante el Servicio de Notificaciones cuando {@code auth-mode=oauth2}. Envia las credenciales del cliente en el
 * cuerpo del formulario ({@code client_secret_post}); nunca registra el secreto ni el token. Cualquier fallo es
 * {@link ServicioNotificacionesNoDisponibleException} (reintentable): el outbox vuelve a intentar.
 */
public final class ClientCredentialsTokenProvider {

    /** Se pide un token nuevo cuando faltan menos de estos segundos para que venza el actual. */
    static final long MARGEN_SEGUNDOS = 30;
    private static final long VIGENCIA_PREDETERMINADA_SEGUNDOS = 60;

    private final HttpClient httpClient;
    private final URI tokenUri;
    private final String clientId;
    private final String clientSecret;
    private final String scope;
    private final Duration timeout;
    private final ObjectMapper objectMapper;
    private final LongSupplier relojSegundos;

    private String token;
    private long venceEnSegundos;

    public ClientCredentialsTokenProvider(
            final HttpClient httpClient,
            final String tokenUri,
            final String clientId,
            final String clientSecret,
            final String scope,
            final Duration timeout,
            final ObjectMapper objectMapper
    ) {
        this(httpClient, tokenUri, clientId, clientSecret, scope, timeout, objectMapper,
                () -> System.currentTimeMillis() / 1000);
    }

    ClientCredentialsTokenProvider(
            final HttpClient httpClient,
            final String tokenUri,
            final String clientId,
            final String clientSecret,
            final String scope,
            final Duration timeout,
            final ObjectMapper objectMapper,
            final LongSupplier relojSegundos
    ) {
        this.httpClient = Objects.requireNonNull(httpClient, "El HttpClient es obligatorio.");
        if (tokenUri == null || tokenUri.isBlank() || clientId == null || clientId.isBlank()
                || clientSecret == null || clientSecret.isBlank()) {
            throw new IllegalArgumentException("token-uri, client-id y client-secret son obligatorios con auth-mode=oauth2.");
        }
        this.tokenUri = URI.create(tokenUri.strip());
        this.clientId = clientId.strip();
        this.clientSecret = clientSecret;
        this.scope = scope == null ? "" : scope.strip();
        this.timeout = Objects.requireNonNull(timeout, "El timeout es obligatorio.");
        this.objectMapper = Objects.requireNonNull(objectMapper, "El ObjectMapper es obligatorio.");
        this.relojSegundos = Objects.requireNonNull(relojSegundos, "El reloj es obligatorio.");
    }

    /** Token vigente; pide uno nuevo si no hay o esta por vencer. */
    public synchronized String token() {
        final long ahora = relojSegundos.getAsLong();
        if (token != null && ahora < venceEnSegundos - MARGEN_SEGUNDOS) {
            return token;
        }
        final JsonNode respuesta = pedir();
        final String nuevo = respuesta.path("access_token").asText("");
        if (nuevo.isBlank()) {
            throw new ServicioNotificacionesNoDisponibleException("El emisor no devolvio un access_token valido.");
        }
        final long vigencia = respuesta.path("expires_in").asLong(VIGENCIA_PREDETERMINADA_SEGUNDOS);
        token = nuevo;
        venceEnSegundos = ahora + (vigencia > 0 ? vigencia : VIGENCIA_PREDETERMINADA_SEGUNDOS);
        return token;
    }

    private JsonNode pedir() {
        final StringBuilder cuerpo = new StringBuilder("grant_type=client_credentials");
        cuerpo.append("&client_id=").append(codificar(clientId)).append("&client_secret=").append(codificar(clientSecret));
        if (!scope.isEmpty()) {
            cuerpo.append("&scope=").append(codificar(scope));
        }
        final HttpRequest peticion = HttpRequest.newBuilder(tokenUri).timeout(timeout)
                .header("Content-Type", "application/x-www-form-urlencoded").header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo.toString(), StandardCharsets.UTF_8)).build();
        try {
            final HttpResponse<String> respuesta = httpClient.send(peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (respuesta.statusCode() != 200) {
                throw new ServicioNotificacionesNoDisponibleException(
                        "El emisor rechazo la solicitud de token de notificaciones (HTTP " + respuesta.statusCode() + ").");
            }
            return objectMapper.readTree(respuesta.body());
        } catch (final IOException exception) {
            throw new ServicioNotificacionesNoDisponibleException("No fue posible obtener el token del emisor.", exception);
        } catch (final InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ServicioNotificacionesNoDisponibleException("Solicitud de token interrumpida.", exception);
        }
    }

    private static String codificar(final String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }
}
