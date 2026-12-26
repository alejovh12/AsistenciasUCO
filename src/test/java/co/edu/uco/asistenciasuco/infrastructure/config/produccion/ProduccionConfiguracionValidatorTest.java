package co.edu.uco.asistenciasuco.infrastructure.config.produccion;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/** TD-108: reglas del perfil de produccion (sin levantar Spring). */
class ProduccionConfiguracionValidatorTest {

    private static final String CLAVE_VALIDA = "0123456789abcdef0123456789abcdef";

    /** Configuracion de produccion completa y correcta; cada prueba la rompe en un solo punto. */
    private static MockEnvironment completo() {
        return new MockEnvironment()
                .withProperty("app.adapters.security.provider", "baseline")
                .withProperty("app.adapters.identity.provider", "baseline")
                .withProperty("app.adapters.vault.provider", "azure_keyvault")
                .withProperty("app.adapters.notification.provider", "outbox")
                .withProperty("app.adapters.parameter-catalog.provider", "sqlserver")
                .withProperty("app.adapters.message-catalog.provider", "sqlserver")
                .withProperty("app.adapters.realtime.emit-enabled", "false")
                .withProperty("app.security.headers.hsts-enabled", "true")
                .withProperty("asistencias.swagger-ui.enabled", "false")
                .withProperty("app.providers.security-baseline-pep.environment", "prod")
                .withProperty("app.providers.security-baseline-pep.application-credential", "cred")
                .withProperty("app.providers.security-baseline-identity.admin-client-secret", "secreto")
                .withProperty("app.providers.security-baseline.issuer-uri", "https://idp.uco.edu.co/realms/security-baseline")
                .withProperty("app.providers.azure-keyvault.endpoint", "https://kv.vault.azure.net/")
                .withProperty("app.providers.minio.access-key", "ak")
                .withProperty("app.providers.minio.secret-key", "sk")
                .withProperty("spring.datasource.url", "jdbc:sqlserver://bd:1433;databaseName=x;encrypt=true")
                .withProperty("spring.datasource.username", "app")
                .withProperty("spring.datasource.password", "pwd")
                .withProperty("asistencias.notificaciones.service.url", "http://notificaciones:8080")
                .withProperty("asistencias.notificaciones.service.api-key", "api")
                .withProperty("asistencias.notificaciones.service.platform-url", "https://asistencias.uco.edu.co")
                .withProperty("app.verificacion-correo.clave-enlace", CLAVE_VALIDA)
                .withProperty("app.security.cors.allowed-origins", "https://asistencias.uco.edu.co");
    }

    private static ProduccionConfiguracionValidator.Resultado validar(final MockEnvironment env) {
        return ProduccionConfiguracionValidator.validar(env);
    }

    @Test
    void configuracionCompletaEsValidaSinAdvertencias() {
        final var resultado = validar(completo());

        assertThat(resultado.errores()).isEmpty();
        assertThat(resultado.advertencias()).isEmpty();
        assertThat(resultado.valido()).isTrue();
    }

    @Test
    void perfilesDevOLocalJuntoAProdSeRechazan() {
        final MockEnvironment env = completo();
        env.setActiveProfiles("prod", "dev", "local");

        assertThat(validar(env).errores()).anyMatch(e -> e.contains("'dev'")).anyMatch(e -> e.contains("'local'"));
    }

    @Test
    void proveedoresLegacyYLocalesSeRechazan() {
        final MockEnvironment env = completo()
                .withProperty("app.adapters.security.provider", "legacy")
                .withProperty("app.adapters.identity.provider", "legacy")
                .withProperty("app.adapters.vault.provider", "local_env");

        assertThat(validar(env).errores())
                .anyMatch(e -> e.contains("app.adapters.security.provider"))
                .anyMatch(e -> e.contains("app.adapters.identity.provider"))
                .anyMatch(e -> e.contains("app.adapters.vault.provider"));
    }

    @Test
    void swaggerHstsYAmbienteDelPepSonObligatorios() {
        final MockEnvironment env = completo()
                .withProperty("asistencias.swagger-ui.enabled", "true")
                .withProperty("app.security.headers.hsts-enabled", "false")
                .withProperty("app.providers.security-baseline-pep.environment", "dev");

        assertThat(validar(env).errores())
                .anyMatch(e -> e.contains("asistencias.swagger-ui.enabled"))
                .anyMatch(e -> e.contains("hsts-enabled"))
                .anyMatch(e -> e.contains("security-baseline-pep.environment"));
    }

    @Test
    void losProveedoresDeCatalogosDebenDeclararseConUnValorConocido() {
        final MockEnvironment env = completo()
                .withProperty("app.adapters.parameter-catalog.provider", "")
                .withProperty("app.adapters.message-catalog.provider", "otro");

        assertThat(validar(env).errores())
                .anyMatch(e -> e.contains("APP_ADAPTERS_PARAMETER_CATALOG_PROVIDER"))
                .anyMatch(e -> e.contains("APP_ADAPTERS_MESSAGE_CATALOG_PROVIDER"));
    }

    @Test
    void azureComoProveedorOContingenciaExigeSuEndpointYSinContingenciaSeAdvierte() {
        assertThat(validar(completo().withProperty("app.adapters.parameter-catalog.provider", "azure_appconfig")).errores())
                .anyMatch(e -> e.contains("AZURE_APPCONFIG_ENDPOINT"));
        final MockEnvironment externo = completo().withProperty("app.adapters.message-catalog.provider", "messageucolab");
        assertThat(validar(externo).errores()).isEmpty();
        assertThat(validar(externo.withProperty("app.providers.messageucolab.fallback", "azure")).errores())
                .anyMatch(e -> e.contains("AZURE_APPCONFIG_ENDPOINT"));
        assertThat(validar(externo.withProperty("app.providers.messageucolab.fallback", "none")).advertencias())
                .anyMatch(a -> a.contains("fallback=none"));
    }

    @Test
    void sinBaulNiNotificacionesPorCorreoNoArranca() {
        final MockEnvironment env = completo()
                .withProperty("app.providers.azure-keyvault.endpoint", " ")
                .withProperty("app.adapters.notification.provider", "log");

        assertThat(validar(env).errores())
                .anyMatch(e -> e.contains("AZURE_KEYVAULT_ENDPOINT"))
                .anyMatch(e -> e.contains("notification.provider=log"));
    }

    @Test
    void cadaSecretoObligatorioAusenteSeNombraSinMostrarValores() {
        final MockEnvironment env = new MockEnvironment()
                .withProperty("app.adapters.security.provider", "baseline")
                .withProperty("app.adapters.identity.provider", "baseline")
                .withProperty("app.adapters.vault.provider", "azure_keyvault")
                .withProperty("app.adapters.notification.provider", "outbox")
                .withProperty("app.security.headers.hsts-enabled", "true")
                .withProperty("asistencias.swagger-ui.enabled", "false")
                .withProperty("app.providers.security-baseline-pep.environment", "prod")
                .withProperty("app.providers.azure-keyvault.endpoint", "https://kv.vault.azure.net/")
                .withProperty("app.providers.security-baseline.issuer-uri", "https://idp.uco.edu.co/realms/x")
                .withProperty("app.security.cors.allowed-origins", "https://asistencias.uco.edu.co");

        final var errores = validar(env).errores();

        assertThat(errores).anyMatch(e -> e.contains("SPRING_DATASOURCE_URL"))
                .anyMatch(e -> e.contains("SPRING_DATASOURCE_USERNAME"))
                .anyMatch(e -> e.contains("SPRING_DATASOURCE_PASSWORD"))
                .anyMatch(e -> e.contains("SECURITY_BASELINE_PEP_APPLICATION_CREDENTIAL"))
                .anyMatch(e -> e.contains("SECURITY_BASELINE_IDENTITY_ADMIN_CLIENT_SECRET"))
                .anyMatch(e -> e.contains("MINIO_ACCESS_KEY"))
                .anyMatch(e -> e.contains("MINIO_SECRET_KEY"))
                .anyMatch(e -> e.contains("NOTIFICACIONES_SERVICE_URL"))
                .anyMatch(e -> e.contains("NOTIFICACIONES_API_KEY"))
                .anyMatch(e -> e.contains("VERIFICACION_CORREO_CLAVE_ENLACE"));
    }

    @Test
    void claveDeEnlaceCortaSeRechazaYDe32CaracteresSeAcepta() {
        assertThat(validar(completo().withProperty("app.verificacion-correo.clave-enlace", "x".repeat(31))).errores())
                .anyMatch(e -> e.contains("VERIFICACION_CORREO_CLAVE_ENLACE"));
        assertThat(validar(completo().withProperty("app.verificacion-correo.clave-enlace", "x".repeat(32))).errores()).isEmpty();
    }

    @Test
    void conOauth2SeExigeElSecretoDeClienteYNoLaClaveApi() {
        final MockEnvironment env = completo().withProperty("asistencias.notificaciones.service.auth-mode", "oauth2");
        env.withProperty("asistencias.notificaciones.service.api-key", "");

        assertThat(validar(env).errores()).anyMatch(e -> e.contains("NOTIFICACIONES_CLIENT_SECRET")).noneMatch(e -> e.contains("NOTIFICACIONES_API_KEY"));
        assertThat(validar(env.withProperty("asistencias.notificaciones.service.client-secret", "s")).errores()).isEmpty();
    }

    @Test
    void conSincronizacionDePerfilesDelPdpSeExigeSuSecreto() {
        final MockEnvironment env = completo().withProperty("app.providers.security-baseline-pdp-admin.enabled", "true");

        assertThat(validar(env).errores()).anyMatch(e -> e.contains("SECURITY_BASELINE_PDP_ADMIN_CLIENT_SECRET"));
        assertThat(validar(env.withProperty("app.providers.security-baseline-pdp-admin.client-secret", "s")).errores()).isEmpty();
    }

    @Test
    void emisorYOrigenesCorsDebenSerHttpsReales() {
        final MockEnvironment env = completo()
                .withProperty("app.providers.security-baseline.issuer-uri", "http://idp.uco.edu.co/realms/x")
                .withProperty("app.security.cors.allowed-origins",
                        "https://asistencias.uco.edu.co, http://asistencias.uco.edu.co, https://*.uco.edu.co, https://localhost:4200, https://127.0.0.1");

        final var errores = validar(env).errores();

        assertThat(errores).anyMatch(e -> e.contains("issuer-uri"));
        assertThat(errores).filteredOn(e -> e.contains("allowed-origins")).hasSize(4);
        assertThat(errores).noneMatch(e -> e.contains("'https://asistencias.uco.edu.co'"));
    }

    @Test
    void sinOrigenesCorsNoArranca() {
        assertThat(validar(completo().withProperty("app.security.cors.allowed-origins", "")).errores())
                .anyMatch(e -> e.contains("APP_SECURITY_CORS_ALLOWED_ORIGINS"));
    }

    @Test
    void laEnlacePublicoDelFrontendDebeSerHttps() {
        assertThat(validar(completo().withProperty("asistencias.notificaciones.service.platform-url", "http://x.uco.edu.co")).errores())
                .anyMatch(e -> e.contains("NOTIFICACIONES_PLATFORM_URL"));
    }

    @Test
    void actuatorNoSeExponeEnTodasLasInterfacesNiConComodin() {
        final MockEnvironment env = completo()
                .withProperty("management.server.address", "0.0.0.0")
                .withProperty("management.endpoints.web.exposure.include", "*");

        assertThat(validar(env).errores()).anyMatch(e -> e.contains("management.server.address")).anyMatch(e -> e.contains("exposure.include"));
        assertThat(validar(completo().withProperty("management.server.address", "10.0.0.5")).errores()).isEmpty();
    }

    @Test
    void advierteSiLaBaseDeDatosNoVerificaTlsOLaEmisionManualSigueActiva() {
        final MockEnvironment env = completo()
                .withProperty("spring.datasource.url", "jdbc:sqlserver://bd:1433;trustServerCertificate=true")
                .withProperty("app.adapters.realtime.emit-enabled", "true");

        final var resultado = validar(env);

        assertThat(resultado.errores()).isEmpty();
        assertThat(resultado.advertencias()).hasSize(2);
    }

    @Test
    void marcadorSinResolverCuentaComoAusenteYNoRompeLaValidacion() {
        final MockEnvironment env = completo().withProperty("spring.datasource.password", "${SPRING_DATASOURCE_PASSWORD}");

        assertThat(validar(env).errores()).anyMatch(e -> e.contains("SPRING_DATASOURCE_PASSWORD"));
    }

    @Test
    void elResultadoEsInmutable() {
        final var resultado = validar(completo());

        org.junit.jupiter.api.Assertions.assertThrows(UnsupportedOperationException.class, () -> resultado.errores().add("x"));
    }

    @Test
    void laBdAlDiaPorEventosExigeLosEventosYSoloAplicaConSqlserver() {
        final MockEnvironment env = completo().withProperty("app.adapters.parameter-catalog.sync-enabled", "true")
                .withProperty("app.adapters.message-catalog.sync-enabled", "true");
        assertThat(validar(env).errores()).isEmpty();
        assertThat(validar(env.withProperty("app.providers.messageucolab.events.enabled", "false")).errores())
                .anyMatch(e -> e.contains("message-catalog.sync-enabled"));
        assertThat(validar(env.withProperty("app.adapters.parameter-catalog.provider", "catalogoparametros")).advertencias())
                .anyMatch(a -> a.contains("parameter-catalog.sync-enabled"));
    }
}
