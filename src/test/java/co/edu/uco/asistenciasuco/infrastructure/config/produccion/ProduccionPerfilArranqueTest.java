package co.edu.uco.asistenciasuco.infrastructure.config.produccion;

import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * TD-108: arranca un contexto Spring real con {@code application.yml} + {@code application-prod.yml} y comprueba lo esencial del
 * perfil: lo que el perfil fija, lo que el post-procesador exige y que un secreto faltante detiene el arranque.
 */
class ProduccionPerfilArranqueTest {

    @Configuration(proxyBeanMethods = false)
    static class ContextoMinimo {
    }

    private static final String[] CONFIGURACION_COMPLETA = {
            // El baul real no esta disponible en la prueba: se desactiva solo la carga; el proveedor sigue siendo azure_keyvault.
            "--app.secrets.runtime-from-vault.enabled=false",
            "--app.providers.azure-keyvault.endpoint=https://kv-prueba.vault.azure.net/",
            "--app.adapters.parameter-catalog.provider=sqlserver",
            "--app.adapters.message-catalog.provider=sqlserver",
            "--spring.datasource.url=jdbc:sqlserver://bd:1433;databaseName=x;encrypt=true",
            "--spring.datasource.username=app",
            "--spring.datasource.password=pwd-de-prueba",
            "--app.providers.security-baseline-pep.application-credential=cred",
            "--app.providers.security-baseline-identity.admin-client-secret=secreto",
            "--app.providers.security-baseline.issuer-uri=https://idp.uco.edu.co/realms/security-baseline",
            "--app.providers.minio.access-key=ak",
            "--app.providers.minio.secret-key=sk",
            "--asistencias.notificaciones.service.url=http://notificaciones:8080",
            "--asistencias.notificaciones.service.api-key=api",
            "--asistencias.notificaciones.service.platform-url=https://asistencias.uco.edu.co",
            "--app.verificacion-correo.clave-enlace=0123456789abcdef0123456789abcdef",
            "--app.security.cors.allowed-origins=https://asistencias.uco.edu.co",
    };

    /**
     * {@code src/test/resources/application.yml} tapa al de produccion en el classpath; para probar lo que el despliegue
     * realmente carga se agrega explicitamente el {@code application.yml} de {@code src/main/resources} (el de perfil prod
     * si se resuelve solo, porque no tiene homonimo en las pruebas).
     */
    private static final String YML_PRINCIPAL = "--spring.config.additional-location=file:src/main/resources/application.yml";
    /** Secretos obligatorios en blanco: aisla la prueba de variables de entorno del equipo que la corre. */
    private static final String[] SECRETOS_EN_BLANCO = {
            "--spring.datasource.url=", "--spring.datasource.username=", "--spring.datasource.password=",
            "--app.providers.security-baseline-pep.application-credential=",
            "--app.providers.security-baseline-identity.admin-client-secret=",
            "--app.providers.minio.access-key=", "--app.providers.minio.secret-key=",
            "--asistencias.notificaciones.service.url=", "--asistencias.notificaciones.service.api-key=",
            "--app.verificacion-correo.clave-enlace=",
    };

    private static ConfigurableApplicationContext arrancar(final String perfil, final String... argumentos) {
        final String[] todos = new String[argumentos.length + 2];
        todos[0] = YML_PRINCIPAL;
        todos[1] = "--spring.main.web-application-type=none"; // application.yml fija servlet; la prueba no levanta servidor
        System.arraycopy(argumentos, 0, todos, 2, argumentos.length);
        return new SpringApplicationBuilder(ContextoMinimo.class)
                .web(WebApplicationType.NONE)
                .profiles(perfil)
                .logStartupInfo(false)
                .run(todos);
    }

    @Test
    void conTodosLosSecretosElPerfilProdArrancaYFijaLoEsencial() {
        try (ConfigurableApplicationContext contexto = arrancar("prod", CONFIGURACION_COMPLETA)) {
            final Environment env = contexto.getEnvironment();

            assertThat(env.getProperty("server.forward-headers-strategy")).isEqualTo("framework");
            assertThat(env.getProperty("asistencias.swagger-ui.enabled")).isEqualTo("false");
            assertThat(env.getProperty("app.adapters.realtime.emit-enabled")).isEqualTo("false");
            assertThat(env.getProperty("app.security.headers.hsts-enabled")).isEqualTo("true");
            assertThat(env.getProperty("app.providers.security-baseline-pep.environment")).isEqualTo("prod");
            assertThat(env.getProperty("app.adapters.security.provider")).isEqualTo("baseline");
            assertThat(env.getProperty("app.adapters.vault.provider")).isEqualTo("azure_keyvault");
            assertThat(env.getProperty("app.adapters.notification.provider")).isEqualTo("outbox");
            assertThat(env.getProperty("management.endpoints.web.exposure.include")).isEqualTo("health,prometheus");
            assertThat(env.getProperty("management.endpoint.health.show-details")).isEqualTo("never");
            assertThat(env.getProperty("management.server.address")).isEqualTo("127.0.0.1");
            assertThat(env.getProperty("server.servlet.session.cookie.secure")).isEqualTo("true");
            assertThat(env.getProperty("server.servlet.session.cookie.same-site")).isEqualTo("strict");
            assertThat(env.getProperty("logging.structured.format.console")).isEqualTo("logstash");
            assertThat(env.getProperty("logging.file.name", "")).isEmpty();
            assertThat(env.getProperty("logging.structured.json.add.environment")).isEqualTo("prod");
        }
    }

    @Test
    void sinSecretosElArranqueFallaNombrandoLasPropiedadesSinValores() {
        final java.util.List<String> argumentos = new java.util.ArrayList<>(java.util.List.of(SECRETOS_EN_BLANCO));
        argumentos.addAll(java.util.List.of(
                "--app.secrets.runtime-from-vault.enabled=false",
                "--APP_ADAPTERS_PARAMETER_CATALOG_PROVIDER=", "--APP_ADAPTERS_MESSAGE_CATALOG_PROVIDER=",
                "--app.providers.security-baseline.issuer-uri=https://idp.uco.edu.co/realms/x",
                "--app.security.cors.allowed-origins=https://asistencias.uco.edu.co",
                "--app.providers.azure-keyvault.endpoint=https://kv-prueba.vault.azure.net/"));
        assertThatThrownBy(() -> arrancar("prod", argumentos.toArray(String[]::new)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Configuracion de produccion invalida")
                .hasMessageContaining("SPRING_DATASOURCE_URL")
                .hasMessageContaining("SPRING_DATASOURCE_PASSWORD")
                .hasMessageContaining("APP_ADAPTERS_PARAMETER_CATALOG_PROVIDER")
                .hasMessageContaining("APP_ADAPTERS_MESSAGE_CATALOG_PROVIDER")
                .hasMessageContaining("MINIO_SECRET_KEY")
                .hasMessageContaining("VERIFICACION_CORREO_CLAVE_ENLACE");
    }

    @Test
    void unOrigenCorsLocalImpideArrancarEnProd() {
        final String[] argumentos = CONFIGURACION_COMPLETA.clone();
        argumentos[argumentos.length - 1] = "--app.security.cors.allowed-origins=http://localhost:4200";

        assertThatThrownBy(() -> arrancar("prod", argumentos))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("allowed-origins");
    }

    /** PB-02: sin configurar nada, backend y procedimientos leen los catalogos de la misma BD. */
    @Test
    void sinConfigurarNadaLosCatalogosSalenDeLaBd() {
        try (ConfigurableApplicationContext contexto = arrancar("integration-sin-prod",
                "--spring.datasource.url=jdbc:sqlserver://x", "--spring.datasource.username=a", "--spring.datasource.password=b",
                "--app.adapters.vault.provider=local_env")) {
            final String yml = contexto.getEnvironment().getProperty("app.adapters.parameter-catalog.provider");
            assertThat(yml).isEqualTo("sqlserver");
            assertThat(contexto.getEnvironment().getProperty("app.adapters.message-catalog.provider")).isEqualTo("sqlserver");
            assertThat(contexto.getEnvironment().getProperty("app.providers.messageucolab.fallback")).isEqualTo("sqlserver");
        }
    }

    @Test
    void sinPerfilProdNoSeValidaNada() {
        try (ConfigurableApplicationContext contexto = arrancar("integration-sin-prod",
                "--spring.datasource.url=jdbc:sqlserver://x", "--spring.datasource.username=a", "--spring.datasource.password=b",
                "--app.adapters.vault.provider=local_env")) {
            assertThat(contexto.getEnvironment().getProperty("server.forward-headers-strategy")).isNull();
        }
    }
}
