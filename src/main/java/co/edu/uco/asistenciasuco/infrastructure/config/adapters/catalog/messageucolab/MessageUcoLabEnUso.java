package co.edu.uco.asistenciasuco.infrastructure.config.adapters.catalog.messageucolab;

import org.springframework.boot.autoconfigure.condition.AnyNestedCondition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * PB-02: se necesita MessageUcoLab si es el proveedor de lectura o si se lee de la BD y sus eventos la mantienen al dia
 * ({@code app.adapters.message-catalog.sync-enabled=true}, apagado por defecto).
 */
class MessageUcoLabEnUso extends AnyNestedCondition {

    MessageUcoLabEnUso() {
        super(ConfigurationPhase.PARSE_CONFIGURATION);
    }

    @ConditionalOnProperty(prefix = "app.adapters.message-catalog", name = "provider", havingValue = "messageucolab")
    static class ComoProveedor {
    }

    @ConditionalOnProperty(prefix = "app.adapters.message-catalog", name = "provider", havingValue = "sqlserver", matchIfMissing = true)
    @ConditionalOnProperty(prefix = "app.adapters.message-catalog", name = "sync-enabled", havingValue = "true")
    static class BdAlDiaPorEventos {
    }
}
