package co.edu.uco.notificaciones.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * TD-124: forma de autenticar a quien llama al servicio. {@code api-key} (predeterminada) exige {@code X-Api-Key}; {@code oauth2}
 * exige un {@code Authorization: Bearer} (JWT de client-credentials) emitido por {@code issuerUri}, sin cambiar el contrato
 * funcional del servicio.
 *
 * @param modo      {@code api-key} o {@code oauth2}
 * @param issuerUri emisor OIDC de los tokens (obligatorio con {@code oauth2}); sus claves publicas (JWKS) se descubren con el
 *                  documento {@code .well-known} del emisor
 * @param audience  audiencia que debe traer el token; vacia = no se exige
 */
@ConfigurationProperties(prefix = "notificaciones.auth")
public record NotificacionesAuthProperties(
        @DefaultValue("api-key") String modo,
        @DefaultValue("") String issuerUri,
        @DefaultValue("") String audience
) {

    public static final String MODO_API_KEY = "api-key";
    public static final String MODO_OAUTH2 = "oauth2";

    public NotificacionesAuthProperties {
        modo = modo == null || modo.isBlank() ? MODO_API_KEY : modo.strip().toLowerCase(java.util.Locale.ROOT);
        if (!MODO_API_KEY.equals(modo) && !MODO_OAUTH2.equals(modo)) {
            throw new IllegalArgumentException("notificaciones.auth.modo debe ser api-key u oauth2.");
        }
        issuerUri = issuerUri == null ? "" : issuerUri.strip();
        audience = audience == null ? "" : audience.strip();
        if (MODO_OAUTH2.equals(modo) && issuerUri.isEmpty()) {
            throw new IllegalArgumentException("notificaciones.auth.issuer-uri es obligatorio con el modo oauth2.");
        }
    }
}
