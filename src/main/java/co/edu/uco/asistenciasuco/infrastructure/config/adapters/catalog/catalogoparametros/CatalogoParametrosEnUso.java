package co.edu.uco.asistenciasuco.infrastructure.config.adapters.catalog.catalogoparametros;

import org.springframework.boot.autoconfigure.condition.AnyNestedCondition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * PB-02: se necesita Catalogo de Parametros si es el proveedor de lectura o si se lee de la BD y sus eventos la mantienen al dia
 * ({@code app.adapters.parameter-catalog.sync-enabled=true}, apagado por defecto).
 */
class CatalogoParametrosEnUso extends AnyNestedCondition {

    CatalogoParametrosEnUso() {
        super(ConfigurationPhase.PARSE_CONFIGURATION);
    }

    @ConditionalOnProperty(prefix = "app.adapters.parameter-catalog", name = "provider", havingValue = "catalogoparametros")
    static class ComoProveedor {
    }

    @ConditionalOnProperty(prefix = "app.adapters.parameter-catalog", name = "provider", havingValue = "sqlserver", matchIfMissing = true)
    @ConditionalOnProperty(prefix = "app.adapters.parameter-catalog", name = "sync-enabled", havingValue = "true")
    static class BdAlDiaPorEventos {
    }
}
