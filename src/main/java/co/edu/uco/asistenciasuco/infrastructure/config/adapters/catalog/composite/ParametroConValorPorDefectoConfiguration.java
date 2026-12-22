package co.edu.uco.asistenciasuco.infrastructure.config.adapters.catalog.composite;

import co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterCatalogPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.catalog.composite.ParametroConValorPorDefectoCatalogAdapter;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository.ParameterCatalogJpaRepository;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;

/**
 * CULM-001 A.2-6 (DEC-018): el {@link ParameterCatalogPort} que reciben los consumidores es el decorador con valores por
 * defecto. El proveedor real (Azure App Configuration o {@code sqlserver}, segun
 * {@code app.adapters.parameter-catalog.provider}) se registra con el calificador {@value #DELEGADO}: el decorador lo recibe
 * por ese calificador, sin inyectarse a si mismo ni crear un ciclo (N9).
 */
@Configuration(proxyBeanMethods = false)
public class ParametroConValorPorDefectoConfiguration {

    public static final String DELEGADO = "parameterCatalogDelegado";
    private static final String PROVEEDOR_EXTERNO = "catalogoparametros";
    private static final String PROPIEDAD_PROVEEDOR = "app.adapters.parameter-catalog.provider";
    private static final String PROPIEDAD_TTL_CACHE_SQL = "app.adapters.sql-catalog-cache.ttl";

    @Bean
    @Primary
    public ParameterCatalogPort parameterCatalogPortConValoresPorDefecto(
            @Qualifier(DELEGADO) final ParameterCatalogPort delegado,
            final ObjectProvider<EntityManager> entityManager,
            final Environment environment
    ) {
        // El Catalogo de Parametros caido al arrancar aun no tiene cache: rige la BD, que es lo que leen los SP (PB-02).
        // El repositorio solo es bean con provider=sqlserver: aqui se crea a mano para no tener dos delegados.
        final ParameterCatalogPort contingencia =
                PROVEEDOR_EXTERNO.equalsIgnoreCase(environment.getProperty(PROPIEDAD_PROVEEDOR, "").trim())
                        ? new ParameterCatalogJpaRepository(entityManager.getObject(), environment.getProperty(PROPIEDAD_TTL_CACHE_SQL, "60s"))
                        : null;
        return new ParametroConValorPorDefectoCatalogAdapter(delegado, contingencia);
    }
}
