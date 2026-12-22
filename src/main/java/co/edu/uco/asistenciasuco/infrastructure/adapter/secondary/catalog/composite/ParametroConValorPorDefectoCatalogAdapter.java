package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.catalog.composite;

import co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterCatalogPort;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.Optional;

/**
 * CULM-001 A.2-6 (DEC-018): decorador del proveedor de parametros configurado (Azure App Configuration o {@code sqlserver}).
 *
 * <p>Delega siempre en el proveedor real. Si el proveedor no tiene la clave o lanza {@link ParameterCatalogException}
 * (p. ej. 401 de Azure en el laboratorio), consulta la contingencia si la hay (solo ante un fallo) y, sin ella, devuelve el valor por defecto de {@link ParametrosPorDefecto} y escribe un WARN
 * con el {@code correlationId}, sin el valor. Sin valor por defecto: un parametro opcional queda vacio (o propaga el
 * fallo del proveedor) y uno obligatorio lanza {@link ParameterNotFoundException}. Asi un catalogo caido no convierte
 * cada lectura en un 500.</p>
 */
public final class ParametroConValorPorDefectoCatalogAdapter implements ParameterCatalogPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(ParametroConValorPorDefectoCatalogAdapter.class);

    private final ParameterCatalogPort delegado;
    private final ParameterCatalogPort contingencia;

    public ParametroConValorPorDefectoCatalogAdapter(final ParameterCatalogPort delegado) {
        this(delegado, null);
    }

    /**
     * @param contingencia catalogo que se consulta cuando el delegado falla, antes del valor por defecto en codigo;
     *                     {@code null} si no hay (el proveedor ya es la BD).
     */
    public ParametroConValorPorDefectoCatalogAdapter(final ParameterCatalogPort delegado, final ParameterCatalogPort contingencia) {
        this.contingencia = contingencia;
        this.delegado = Objects.requireNonNull(delegado, "El proveedor de parametros delegado es obligatorio.");
    }

    @Override
    public Optional<String> getParameter(final String group, final String key) {
        final Optional<String> porDefecto = ParametrosPorDefecto.valor(group, key);
        try {
            final Optional<String> valor = Objects.requireNonNullElse(delegado.getParameter(group, key), Optional.empty());
            if (valor.isPresent()) {
                if (esNumericoInvalido(group, key, valor.get())) {
                    avisar(group, key, "valor no numerico o fuera de rango");
                    return porDefecto;
                }
                return valor;
            }
            porDefecto.ifPresent(ignorado -> avisar(group, key, "sin valor en el proveedor"));
            return porDefecto;
        } catch (final ParameterCatalogException exception) {
            final Optional<String> respaldo = leerContingencia(group, key);
            if (respaldo.isPresent()) {
                LOGGER.warn("Parametro resuelto con la contingencia (BD). parametro={}:{}, causa={}, correlationId={}",
                        group, key, exception.getClass().getSimpleName(), CorrelationIdContext.getAsString());
                return respaldo;
            }
            if (porDefecto.isEmpty()) {
                throw exception;
            }
            avisar(group, key, exception.getClass().getSimpleName());
            return porDefecto;
        }
    }

    /** Valor de la contingencia, o vacio si no hay contingencia, tambien falla o trae un numero invalido. */
    private Optional<String> leerContingencia(final String group, final String key) {
        if (contingencia == null) {
            return Optional.empty();
        }
        try {
            return contingencia.getParameter(group, key).filter(valor -> !esNumericoInvalido(group, key, valor));
        } catch (final ParameterCatalogException _) {
            return Optional.empty();
        }
    }

    @Override
    public String getRequiredParameter(final String group, final String key) {
        return getParameter(group, key).orElseThrow(() -> new ParameterNotFoundException(group, key));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getParameterAs(final String group, final String key, final Class<T> targetType) {
        final String valor = getRequiredParameter(group, key).strip();
        if (targetType == String.class) {
            return (T) valor;
        }
        if (targetType == Integer.class || targetType == int.class) {
            return (T) Integer.valueOf(valor);
        }
        if (targetType == Long.class || targetType == long.class) {
            return (T) Long.valueOf(valor);
        }
        if (targetType == Boolean.class || targetType == boolean.class) {
            return (T) Boolean.valueOf(valor);
        }
        if (targetType == Double.class || targetType == double.class) {
            return (T) Double.valueOf(valor);
        }
        throw new IllegalArgumentException("Tipo destino no soportado para conversion directa: " + targetType.getName());
    }

    /**
     * H-36: unico punto de validacion de los parametros numericos que lee el backend. El Catalogo de Parametros externo guarda
     * cualquier texto; un parametro con valor numerico por defecto cuyo valor no es un entero dentro de su rango rige el valor
     * por defecto (el aviso no repite el valor leido).
     */
    private static boolean esNumericoInvalido(final String group, final String key, final String valor) {
        return ParametrosPorDefecto.rangoEntero(group, key)
                .map(rango -> {
                    try {
                        return !rango.contiene(Long.parseLong(valor.strip()));
                    } catch (final NumberFormatException _) {
                        return true;
                    }
                })
                .orElse(false);
    }

    /** El proveedor real (para invalidaciones de cache que dependen de su tipo concreto). */
    public ParameterCatalogPort delegado() {
        return delegado;
    }

    private static void avisar(final String group, final String key, final String causa) {
        LOGGER.warn("Parametro resuelto con el valor por defecto en codigo (DEC-018). parametro={}:{}, causa={}, correlationId={}",
                group, key, causa, CorrelationIdContext.getAsString());
    }
}
