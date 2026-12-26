package co.edu.uco.asistenciasuco.infrastructure.config.produccion;

import org.springframework.core.env.Environment;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * TD-108: reglas que el backend exige para arrancar con el perfil {@code prod}. Solo mira propiedades (nunca imprime un valor
 * de secreto): cada incumplimiento nombra la propiedad y la variable de entorno que debe corregirse.
 *
 * <p>Corre despues de que el baul de secretos aporta los suyos, de modo que un secreto resuelto desde Key Vault cuenta como
 * presente. Las advertencias no detienen el arranque; los errores si.</p>
 */
public final class ProduccionConfiguracionValidator {

    /** Longitud minima de {@code app.verificacion-correo.clave-enlace} (TD-126). */
    static final int LONGITUD_MINIMA_CLAVE_ENLACE = 32;

    public record Resultado(List<String> errores, List<String> advertencias) {
        public Resultado {
            errores = List.copyOf(errores);
            advertencias = List.copyOf(advertencias);
        }

        public boolean valido() {
            return errores.isEmpty();
        }
    }

    private final Environment env;
    private final List<String> errores = new ArrayList<>();
    private final List<String> advertencias = new ArrayList<>();

    private ProduccionConfiguracionValidator(final Environment env) {
        this.env = Objects.requireNonNull(env, "Environment es obligatorio.");
    }

    public static Resultado validar(final Environment env) {
        final ProduccionConfiguracionValidator validador = new ProduccionConfiguracionValidator(env);
        validador.perfiles();
        validador.proveedores();
        validador.secretos();
        validador.transporte();
        validador.exposicion();
        return new Resultado(validador.errores, validador.advertencias);
    }

    private void perfiles() {
        for (final String perfil : env.getActiveProfiles()) {
            if ("dev".equals(perfil) || "local".equals(perfil)) {
                errores.add("El perfil '" + perfil + "' no puede estar activo junto a 'prod' (SPRING_PROFILES_ACTIVE).");
            }
        }
    }

    private void proveedores() {
        exigirIgual("app.adapters.security.provider", "baseline", "APP_ADAPTERS_SECURITY_PROVIDER", "legacy (Keycloak propio) es solo de contingencia");
        exigirIgual("app.adapters.identity.provider", "baseline", "APP_ADAPTERS_IDENTITY_PROVIDER", "legacy (Keycloak propio) es solo de contingencia");
        exigirIgual("app.adapters.vault.provider", "azure_keyvault", "APP_ADAPTERS_VAULT_PROVIDER", "los secretos salen de Key Vault, no de variables locales");
        exigirIgual("app.security.headers.hsts-enabled", "true", "APP_SECURITY_HSTS_ENABLED", "HSTS debe quedar activo");
        exigirIgual("asistencias.swagger-ui.enabled", "false", "ASISTENCIAS_SWAGGER_UI_ENABLED", "Swagger UI no se publica en produccion");
        exigirIgual("app.providers.security-baseline-pep.environment", "prod", "SECURITY_BASELINE_PEP_ENVIRONMENT", "el PEP debe declarar el ambiente prod");
        catalogos();
        if (esVacio("app.providers.azure-keyvault.endpoint")) {
            errores.add("Falta app.providers.azure-keyvault.endpoint (AZURE_KEYVAULT_ENDPOINT): sin el baul no hay secretos de ejecucion.");
        }
        final String notificaciones = valor("app.adapters.notification.provider", "log");
        if ("log".equals(notificaciones)) {
            errores.add("app.adapters.notification.provider=log no envia correos; use outbox o composite (APP_ADAPTERS_NOTIFICATION_PROVIDER).");
        }
    }

    /** PB-02: el origen de parametros y mensajes se declara a proposito; nunca se hereda de un valor por defecto. */
    private void catalogos() {
        final String parametros = exigirDeclarado("app.adapters.parameter-catalog.provider", "APP_ADAPTERS_PARAMETER_CATALOG_PROVIDER",
                List.of("sqlserver", "azure_appconfig", "catalogoparametros"));
        final String mensajes = exigirDeclarado("app.adapters.message-catalog.provider", "APP_ADAPTERS_MESSAGE_CATALOG_PROVIDER",
                List.of("sqlserver", "azure", "messageucolab"));
        final String contingencia = "messageucolab".equals(mensajes)
                ? valor("app.providers.messageucolab.fallback", "sqlserver").trim().toLowerCase(Locale.ROOT) : "";
        final boolean usaAzure = "azure_appconfig".equals(parametros) || "azure".equals(mensajes) || "azure".equals(contingencia);
        if (usaAzure && esVacio("app.providers.azure-appconfig.endpoint")) {
            errores.add("Falta app.providers.azure-appconfig.endpoint (AZURE_APPCONFIG_ENDPOINT): lo exige el proveedor o la contingencia azure.");
        }
        sincronizacion("app.adapters.parameter-catalog.sync-enabled", parametros, "app.providers.catalogo-parametros.events.enabled");
        sincronizacion("app.adapters.message-catalog.sync-enabled", mensajes, "app.providers.messageucolab.events.enabled");
        if ("none".equals(contingencia)) {
            advertencias.add("app.providers.messageucolab.fallback=none: si MessageUcoLab falla, el usuario ve el codigo y no el texto.");
        }
    }

    /** PB-02: con {@code sync-enabled} la BD solo se mantiene al dia si es el proveedor y los eventos del catalogo estan activos. */
    private void sincronizacion(final String propiedad, final String proveedor, final String eventos) {
        if (!"true".equalsIgnoreCase(valor(propiedad, "false").trim())) {
            return;
        }
        if (!"sqlserver".equals(proveedor)) {
            advertencias.add(propiedad + "=true solo aplica con el proveedor sqlserver; con " + proveedor + " no tiene efecto.");
        } else if ("false".equalsIgnoreCase(valor(eventos, "true").trim())) {
            errores.add(propiedad + "=true exige " + eventos + "=true: sin eventos la BD no recibe los cambios del catalogo.");
        }
    }

    private String exigirDeclarado(final String propiedad, final String variable, final List<String> admitidos) {
        final String actual = valor(propiedad, "").trim().toLowerCase(Locale.ROOT);
        if (!admitidos.contains(actual)) {
            errores.add(propiedad + " (" + variable + ") debe declararse con uno de: " + String.join(", ", admitidos) + ".");
        }
        return actual;
    }

    private void secretos() {
        exigir("spring.datasource.url", "SPRING_DATASOURCE_URL");
        exigir("spring.datasource.username", "SPRING_DATASOURCE_USERNAME");
        exigir("spring.datasource.password", "SPRING_DATASOURCE_PASSWORD");
        exigir("app.providers.security-baseline-pep.application-credential", "SECURITY_BASELINE_PEP_APPLICATION_CREDENTIAL");
        exigir("app.providers.security-baseline-identity.admin-client-secret", "SECURITY_BASELINE_IDENTITY_ADMIN_CLIENT_SECRET");
        exigir("app.providers.minio.access-key", "MINIO_ACCESS_KEY");
        exigir("app.providers.minio.secret-key", "MINIO_SECRET_KEY");
        if ("true".equalsIgnoreCase(valor("app.providers.security-baseline-pdp-admin.enabled", "false"))) {
            exigir("app.providers.security-baseline-pdp-admin.client-secret", "SECURITY_BASELINE_PDP_ADMIN_CLIENT_SECRET");
        }
        exigir("asistencias.notificaciones.service.url", "NOTIFICACIONES_SERVICE_URL");
        final String autenticacion = valor("asistencias.notificaciones.service.auth-mode", "api-key");
        if ("oauth2".equalsIgnoreCase(autenticacion)) {
            exigir("asistencias.notificaciones.service.client-secret", "NOTIFICACIONES_CLIENT_SECRET");
        } else {
            exigir("asistencias.notificaciones.service.api-key", "NOTIFICACIONES_API_KEY");
        }
        final String clave = valor("app.verificacion-correo.clave-enlace", "");
        if (clave.length() < LONGITUD_MINIMA_CLAVE_ENLACE) {
            errores.add("app.verificacion-correo.clave-enlace (VERIFICACION_CORREO_CLAVE_ENLACE) debe tener al menos "
                    + LONGITUD_MINIMA_CLAVE_ENLACE + " caracteres (TD-126).");
        }
        final String urlBd = valor("spring.datasource.url", "").toLowerCase(Locale.ROOT);
        if (urlBd.contains("trustservercertificate=true") || urlBd.contains("encrypt=false")) {
            advertencias.add("spring.datasource.url desactiva la verificacion TLS de SQL Server (trustServerCertificate=true o encrypt=false).");
        }
    }

    private void transporte() {
        final String emisor = valor("app.providers.security-baseline.issuer-uri", "");
        if (!esHttps(emisor)) {
            errores.add("app.providers.security-baseline.issuer-uri (SECURITY_BASELINE_ISSUER_URI) debe ser una URL https.");
        }
        final String origenes = valor("app.security.cors.allowed-origins", "");
        if (origenes.isBlank()) {
            errores.add("Falta app.security.cors.allowed-origins (APP_SECURITY_CORS_ALLOWED_ORIGINS) con el origen https de la SPA.");
        }
        for (final String origen : origenes.split(",")) {
            final String limpio = origen.trim();
            if (limpio.isEmpty()) {
                continue;
            }
            if (limpio.contains("*") || !esHttps(limpio) || esLoopback(limpio)) {
                errores.add("app.security.cors.allowed-origins solo admite origenes https reales, sin comodines ni localhost: se rechaza '"
                        + limpio + "'.");
            }
        }
        final String urlPlataforma = valor("asistencias.notificaciones.service.platform-url", "");
        if (!urlPlataforma.isBlank() && !esHttps(urlPlataforma)) {
            errores.add("asistencias.notificaciones.service.platform-url (NOTIFICACIONES_PLATFORM_URL) debe ser https: arma los enlaces de los correos.");
        }
    }

    private void exposicion() {
        final String direccion = valor("management.server.address", "127.0.0.1").trim();
        if ("0.0.0.0".equals(direccion) || "::".equals(direccion) || "[::]".equals(direccion)) {
            errores.add("management.server.address (MANAGEMENT_SERVER_ADDRESS) no puede ser " + direccion
                    + ": Actuator y Prometheus no se exponen en todas las interfaces (TD-022).");
        }
        final String exposicion = valor("management.endpoints.web.exposure.include", "");
        if (exposicion.contains("*")) {
            errores.add("management.endpoints.web.exposure.include no puede ser '*': solo health y prometheus.");
        }
        if (!"false".equalsIgnoreCase(valor("app.adapters.realtime.emit-enabled", "true"))) {
            advertencias.add("app.adapters.realtime.emit-enabled esta activo: POST /api/v1/realtime/emit queda disponible al ADMINISTRADOR.");
        }
    }

    /** Lee una propiedad; un marcador sin resolver (por ejemplo un secreto obligatorio sin variable) cuenta como ausente. */
    private String valor(final String propiedad, final String defecto) {
        try {
            final String leido = env.getProperty(propiedad);
            return leido == null ? defecto : leido;
        } catch (final IllegalArgumentException _) {
            return defecto;
        }
    }

    private void exigir(final String propiedad, final String variable) {
        if (esVacio(propiedad)) {
            errores.add("Falta " + propiedad + " (" + variable + " o su secreto en Key Vault).");
        }
    }

    private void exigirIgual(final String propiedad, final String esperado, final String variable, final String motivo) {
        final String actual = valor(propiedad, null);
        if (actual == null || !esperado.equalsIgnoreCase(actual.trim())) {
            errores.add(propiedad + " debe ser '" + esperado + "' (" + variable + ")"
                    + (motivo.isEmpty() ? "." : ": " + motivo + "."));
        }
    }

    private boolean esVacio(final String propiedad) {
        final String valor = valor(propiedad, null);
        return valor == null || valor.isBlank();
    }

    private static boolean esHttps(final String url) {
        try {
            final URI uri = URI.create(url.trim());
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null;
        } catch (final IllegalArgumentException _) {
            return false;
        }
    }

    private static boolean esLoopback(final String url) {
        try {
            final String host = URI.create(url.trim()).getHost();
            return host == null || "localhost".equalsIgnoreCase(host) || host.startsWith("127.") || "::1".equals(host)
                    || host.endsWith(".localhost");
        } catch (final IllegalArgumentException _) {
            return true;
        }
    }
}
