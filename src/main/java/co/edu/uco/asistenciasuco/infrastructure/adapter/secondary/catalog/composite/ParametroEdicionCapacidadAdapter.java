package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.catalog.composite;

import co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParametroEdicionCapacidadPort;

/**
 * CULM-001 D.3 ([SUPUESTO-D-06]): la edicion de parametros solo tiene efecto cuando el catalogo activo es SQL Server
 * ({@code app.adapters.parameter-catalog.provider=sqlserver}, DEC-018). Con Azure App Configuration la edicion en BD
 * crearia dos verdades y se responde 409 {@code PRM_010}. PB-02: con la BD al dia por eventos ({@code sync-enabled}) manda el
 * Catalogo de Parametros, que sobrescribiria lo editado aqui: tampoco se admite.
 */
public final class ParametroEdicionCapacidadAdapter implements ParametroEdicionCapacidadPort {

    public static final String PROVEEDOR_SQLSERVER = "sqlserver";

    private final String proveedor;
    private final boolean sincronizadoPorEventos;

    public ParametroEdicionCapacidadAdapter(final String proveedor) {
        this(proveedor, false);
    }

    public ParametroEdicionCapacidadAdapter(final String proveedor, final boolean sincronizadoPorEventos) {
        this.proveedor = proveedor;
        this.sincronizadoPorEventos = sincronizadoPorEventos;
    }

    @Override
    public boolean admiteEdicion() {
        return !sincronizadoPorEventos && proveedor != null && PROVEEDOR_SQLSERVER.equalsIgnoreCase(proveedor.strip());
    }
}
