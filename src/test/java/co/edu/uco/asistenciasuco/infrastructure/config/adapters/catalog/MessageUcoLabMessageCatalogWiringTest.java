package co.edu.uco.asistenciasuco.infrastructure.config.adapters.catalog;

import co.edu.uco.asistenciasuco.application.secondaryports.catalog.MessageCatalogPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.catalog.azure.AzureAppConfigMessageCatalogAdapter;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.catalog.messageucolab.MessageUcoLabMessageCatalogAdapter;
import co.edu.uco.asistenciasuco.infrastructure.config.adapters.catalog.azure.AzureAppConfigMessageCatalogAdapterConfiguration;
import co.edu.uco.asistenciasuco.infrastructure.config.adapters.catalog.messageucolab.MessageUcoLabMessageCatalogAdapterConfiguration;
import co.edu.uco.messageucolab.client.api.MessageReader;
import co.edu.uco.messageucolab.client.autoconfigure.MessageUcoLabAutoConfiguration;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.webclient.autoconfigure.WebClientAutoConfiguration;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * El selector {@code app.adapters.message-catalog.provider} elige el adaptador sin tocar Application, y el starter
 * oficial de MessageUcoLab (que se autoconfigura siempre) no impide arrancar con otro provider.
 */
class MessageUcoLabMessageCatalogWiringTest {

    private static final String[] CONEXION = {
            "messageucolab.url=http://localhost:8000",
            "messageucolab.application-id=11111111-1111-1111-1111-111111111111",
            "messageucolab.environment-id=22222222-2222-2222-2222-222222222222",
            "app.providers.azure-appconfig.endpoint=https://uco-test.azconfig.io"
    };

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(WebClientAutoConfiguration.class, MessageUcoLabAutoConfiguration.class))
            .withUserConfiguration(
                    MessageUcoLabMessageCatalogAdapterConfiguration.class,
                    AzureAppConfigMessageCatalogAdapterConfiguration.class);

    @Test
    void provider_messageucolab_registra_el_adaptador_de_messageucolab_con_fallback_azure() {
        runner.withPropertyValues(CONEXION).withPropertyValues("app.adapters.message-catalog.provider=messageucolab",
                        "app.providers.messageucolab.fallback=azure")
                .run(context -> {
                    assertEquals(1, context.getBeansOfType(MessageCatalogPort.class).size());
                    assertInstanceOf(MessageUcoLabMessageCatalogAdapter.class, context.getBean(MessageCatalogPort.class));
                    assertNotNull(context.getBean(MessageReader.class));
                });
    }

    @Test
    void provider_messageucolab_sin_fallback_tambien_arranca() {
        runner.withPropertyValues(CONEXION).withPropertyValues(
                        "app.adapters.message-catalog.provider=messageucolab",
                        "app.providers.messageucolab.fallback=none",
                        "app.providers.messageucolab.timeout=5s",
                        "app.providers.messageucolab.code-aliases.ERR_CORRELACION_REQUERIDA=CORR_REQ")
                .run(context -> assertInstanceOf(MessageUcoLabMessageCatalogAdapter.class, context.getBean(MessageCatalogPort.class)));
    }

    @Test
    void sec12_messageucolab_sin_contingencia_arranca_sin_endpoint_de_app_configuration() {
        runner.withPropertyValues(CONEXION[0], CONEXION[1], CONEXION[2]).withPropertyValues(
                        "app.adapters.message-catalog.provider=messageucolab",
                        "app.providers.messageucolab.fallback=none")
                .run(context -> assertInstanceOf(MessageUcoLabMessageCatalogAdapter.class, context.getBean(MessageCatalogPort.class)));
    }

    @Test
    void sec12_messageucolab_con_contingencia_azure_y_sin_endpoint_falla_con_mensaje_claro() {
        runner.withPropertyValues(CONEXION[0], CONEXION[1], CONEXION[2]).withPropertyValues(
                        "app.adapters.message-catalog.provider=messageucolab",
                        "app.providers.messageucolab.fallback=azure",
                        "app.providers.azure-appconfig.endpoint=")
                .run(context -> {
                    assertNotNull(context.getStartupFailure());
                    org.junit.jupiter.api.Assertions.assertTrue(
                            org.springframework.core.NestedExceptionUtils.getMostSpecificCause(context.getStartupFailure()).getMessage()
                                    .contains("AZURE_APPCONFIG_ENDPOINT"));
                });
    }

    @Test
    void provider_azure_registra_azure_y_no_el_adaptador_de_messageucolab() {
        runner.withPropertyValues(CONEXION).withPropertyValues("app.adapters.message-catalog.provider=azure")
                .run(context -> {
                    assertEquals(1, context.getBeansOfType(MessageCatalogPort.class).size());
                    assertInstanceOf(AzureAppConfigMessageCatalogAdapter.class, context.getBean(MessageCatalogPort.class));
                });
    }

    @Test
    void starter_con_valores_por_defecto_del_yml_arranca_aunque_el_provider_sea_azure() {
        runner.withPropertyValues(
                        "messageucolab.url=http://localhost:8000",
                        "messageucolab.application-id=",
                        "messageucolab.environment-id=",
                        "app.providers.azure-appconfig.endpoint=https://uco-test.azconfig.io",
                        "app.adapters.message-catalog.provider=azure")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    assertInstanceOf(AzureAppConfigMessageCatalogAdapter.class, context.getBean(MessageCatalogPort.class));
                });
    }

    /** B-01: con MessageUcoLab apagado la activacion de cuenta mostraba "VCE_006"; el texto vigente esta en la BD. */
    @Test
    void b01_messageucolab_caido_con_contingencia_sqlserver_entrega_el_texto_de_la_bd() {
        final String texto = "Su correo fue verificado. Ya puede iniciar sesión.";
        runner.withBean(EntityManager.class, () -> entityManagerConMensaje("VCE_006", texto))
                .withPropertyValues(
                        "messageucolab.url=http://127.0.0.1:1",
                        CONEXION[1], CONEXION[2],
                        "app.adapters.message-catalog.provider=messageucolab",
                        "app.providers.messageucolab.timeout=500ms",
                        "app.providers.messageucolab.fallback=sqlserver")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    assertEquals(1, context.getBeansOfType(MessageCatalogPort.class).size());
                    assertEquals(texto, context.getBean(MessageCatalogPort.class).getUserMessage("VCE_006"));
                });
    }

    @Test
    void pb02_sin_declarar_contingencia_rige_la_bd_y_no_se_exige_azure() {
        runner.withBean(EntityManager.class, () -> entityManagerConMensaje("VCE_006", "Texto de la BD"))
                .withPropertyValues("messageucolab.url=http://127.0.0.1:1", CONEXION[1], CONEXION[2],
                        "app.adapters.message-catalog.provider=messageucolab", "app.providers.messageucolab.timeout=500ms")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    assertEquals("Texto de la BD", context.getBean(MessageCatalogPort.class).getUserMessage("VCE_006"));
                });
    }

    @Test
    void pb02_sin_declarar_proveedor_no_se_activa_azure() {
        runner.run(context -> {
            assertNull(context.getStartupFailure());
            assertEquals(0, context.getBeansOfType(MessageCatalogPort.class).size());
        });
    }

    @SuppressWarnings("unchecked")
    private static EntityManager entityManagerConMensaje(final String codigo, final String texto) {
        final EntityManager entityManager = mock(EntityManager.class);
        final TypedQuery<String> consulta = mock(TypedQuery.class);
        when(entityManager.createQuery(anyString(), eq(String.class))).thenReturn(consulta);
        when(consulta.setParameter(anyString(), any())).thenReturn(consulta);
        when(consulta.setParameter("codigo", codigo)).thenReturn(consulta);
        when(consulta.setMaxResults(anyInt())).thenReturn(consulta);
        when(consulta.getResultList()).thenReturn(List.of(texto));
        return entityManager;
    }
}
