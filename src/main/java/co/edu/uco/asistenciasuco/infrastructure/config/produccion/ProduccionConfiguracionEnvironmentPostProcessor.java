package co.edu.uco.asistenciasuco.infrastructure.config.produccion;

import org.apache.commons.logging.Log;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

import java.util.Arrays;

/**
 * TD-108: con el perfil {@code prod} activo, el arranque falla si la configuracion de produccion esta incompleta o es insegura
 * (ver {@link ProduccionConfiguracionValidator}). Corre justo despues de la carga de secretos desde el baul
 * ({@code ConfigDataEnvironmentPostProcessor.ORDER + 1}), de modo que un secreto de Key Vault cuenta como presente. Sin el
 * perfil {@code prod} no hace nada. Se registra en {@code META-INF/spring.factories}.
 */
public class ProduccionConfiguracionEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    static final String PERFIL = "prod";

    private final Log log;

    public ProduccionConfiguracionEnvironmentPostProcessor(final DeferredLogFactory logFactory) {
        this.log = logFactory.getLog(ProduccionConfiguracionEnvironmentPostProcessor.class);
    }

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {
        if (Arrays.stream(environment.getActiveProfiles()).noneMatch(PERFIL::equals)) {
            return;
        }
        final ProduccionConfiguracionValidator.Resultado resultado = ProduccionConfiguracionValidator.validar(environment);
        for (final String advertencia : resultado.advertencias()) {
            log.warn("Perfil prod: " + advertencia);
        }
        if (!resultado.valido()) {
            throw new IllegalStateException("Configuracion de produccion invalida (" + resultado.errores().size() + " problemas):\n - "
                    + String.join("\n - ", resultado.errores()));
        }
    }

    @Override
    public int getOrder() {
        return ConfigDataEnvironmentPostProcessor.ORDER + 2;
    }
}
