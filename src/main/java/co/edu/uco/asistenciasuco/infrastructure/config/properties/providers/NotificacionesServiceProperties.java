package co.edu.uco.asistenciasuco.infrastructure.config.properties.providers;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Conexion con el Servicio de Notificaciones UCO (F4). La URL vacia significa "servicio no configurado": el canal
 * {@code servicio} no se activa y la administracion responde 503. La clave de API es secreta: nunca se imprime.
 *
 * @param url                   base del servicio (p. ej. {@code http://ext-notificaciones-servicio:8080}), sin barra final
 * @param apiKey                valor de la cabecera {@code X-Api-Key}
 * @param connectTimeout        tiempo maximo para abrir la conexion
 * @param readTimeout           tiempo maximo de toda la peticion (respuesta incluida)
 * @param aplicacion            identificador de esta aplicacion ante el servicio
 * @param idioma                idioma por defecto de los avisos
 * @param requireConfirmedEmail si es true, solo se envia a correos confirmados (excepto verificacion y activacion)
 * @param platformUrl           URL publica del frontend, usada para armar los enlaces de verificacion y activacion
 * @param authMode              TD-124: {@code api-key} (predeterminado, cabecera {@code X-Api-Key}) u {@code oauth2} (Authorization
 *                              Bearer con un token de client-credentials del emisor de Seguridad)
 * @param tokenUri              endpoint de token del emisor (obligatorio con {@code oauth2})
 * @param clientId              identidad de servicio del backend ante el emisor (obligatorio con {@code oauth2})
 * @param clientSecret          secreto de esa identidad; nunca se imprime (obligatorio con {@code oauth2})
 * @param scope                 scope pedido al emisor; vacio = el predeterminado de la identidad
 */
@ConfigurationProperties(prefix = "asistencias.notificaciones.service")
public record NotificacionesServiceProperties(
        @DefaultValue("") String url,
        @DefaultValue("") String apiKey,
        @DefaultValue("2s") Duration connectTimeout,
        @DefaultValue("10s") Duration readTimeout,
        @DefaultValue("asistencias") String aplicacion,
        @DefaultValue("es") String idioma,
        @DefaultValue("false") boolean requireConfirmedEmail,
        @DefaultValue("") String platformUrl,
        @DefaultValue("api-key") String authMode,
        @DefaultValue("") String tokenUri,
        @DefaultValue("") String clientId,
        @DefaultValue("") String clientSecret,
        @DefaultValue("") String scope
) {

    public static final String MODO_API_KEY = "api-key";
    public static final String MODO_OAUTH2 = "oauth2";

    /** Constructor sin autenticacion OAuth2 (modo {@code api-key}); lo usan el codigo y las pruebas anteriores a TD-124. */
    public NotificacionesServiceProperties(
            final String url, final String apiKey, final Duration connectTimeout, final Duration readTimeout,
            final String aplicacion, final String idioma, final boolean requireConfirmedEmail, final String platformUrl
    ) {
        this(url, apiKey, connectTimeout, readTimeout, aplicacion, idioma, requireConfirmedEmail, platformUrl,
                MODO_API_KEY, "", "", "", "");
    }

    @ConstructorBinding
    public NotificacionesServiceProperties {
        url = validarUrl(url, "url");
        apiKey = apiKey == null ? "" : apiKey.strip();
        connectTimeout = validarDuracion(connectTimeout, Duration.ofSeconds(2), "connect-timeout");
        readTimeout = validarDuracion(readTimeout, Duration.ofSeconds(10), "read-timeout");
        aplicacion = aplicacion == null || aplicacion.isBlank() ? "asistencias" : aplicacion.strip();
        idioma = idioma == null || idioma.isBlank() ? "es" : idioma.strip();
        platformUrl = validarUrl(platformUrl, "platform-url");
        authMode = authMode == null || authMode.isBlank() ? MODO_API_KEY : authMode.strip().toLowerCase(java.util.Locale.ROOT);
        if (!MODO_API_KEY.equals(authMode) && !MODO_OAUTH2.equals(authMode)) {
            throw new IllegalArgumentException("asistencias.notificaciones.service.auth-mode debe ser api-key u oauth2.");
        }
        tokenUri = validarUrl(tokenUri, "token-uri");
        clientId = clientId == null ? "" : clientId.strip();
        clientSecret = clientSecret == null ? "" : clientSecret.strip();
        scope = scope == null ? "" : scope.strip();
        if (MODO_OAUTH2.equals(authMode) && !url.isEmpty()
                && (tokenUri.isEmpty() || clientId.isEmpty() || clientSecret.isEmpty())) {
            throw new IllegalArgumentException("asistencias.notificaciones.service.token-uri, client-id y client-secret son "
                    + "obligatorios con auth-mode=oauth2.");
        }
    }

    /** {@code true} cuando el servicio se autentica con OAuth2 client-credentials en lugar de {@code X-Api-Key}. */
    public boolean usaOauth2() {
        return MODO_OAUTH2.equals(authMode);
    }

    /** {@code true} cuando hay una URL del servicio configurada. */
    public boolean configurado() {
        return !url.isEmpty();
    }

    private static String validarUrl(final String valor, final String nombre) {
        final String limpio = valor == null ? "" : valor.strip();
        if (limpio.isEmpty()) {
            return "";
        }
        if (!limpio.startsWith("http://") && !limpio.startsWith("https://")) {
            throw new IllegalArgumentException(
                    "asistencias.notificaciones.service." + nombre + " debe iniciar con http:// o https://.");
        }
        return limpio.endsWith("/") ? limpio.substring(0, limpio.length() - 1) : limpio;
    }

    private static Duration validarDuracion(final Duration valor, final Duration porDefecto, final String nombre) {
        final Duration efectivo = valor == null ? porDefecto : valor;
        if (efectivo.isZero() || efectivo.isNegative()) {
            throw new IllegalArgumentException(
                    "asistencias.notificaciones.service." + nombre + " debe ser mayor que cero.");
        }
        return efectivo;
    }

    @Override
    public String toString() {
        return "NotificacionesServiceProperties[url=" + url + ", apiKey=[PROTECTED], authMode=" + authMode + ", clientSecret=[PROTECTED], connectTimeout=" + connectTimeout
                + ", readTimeout=" + readTimeout + ", aplicacion=" + aplicacion + ", idioma=" + idioma
                + ", requireConfirmedEmail=" + requireConfirmedEmail + ", platformUrl=" + platformUrl + "]";
    }
}
