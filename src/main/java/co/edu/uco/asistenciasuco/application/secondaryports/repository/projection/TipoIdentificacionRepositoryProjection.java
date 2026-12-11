package co.edu.uco.asistenciasuco.application.secondaryports.repository.projection;

import java.util.UUID;

/**
 * Proyeccion del puerto secundario para resultados de tipo de identificacion.
 */
public final class TipoIdentificacionRepositoryProjection {

    private final UUID id;
    private final String tipoIdentificacion;
    private final String nombre;
    private final Boolean admiteLetras;
    private final Integer longitudMinima;
    private final Integer longitudMaxima;

    public TipoIdentificacionRepositoryProjection(
            final UUID id,
            final String tipoIdentificacion,
            final String nombre
    ) {
        this(id, tipoIdentificacion, nombre, null, null, null);
    }

    /**
     * TD-006B: incluye la regla de formato del numero de identificacion del tipo (uv_tipo_identificacion).
     */
    public TipoIdentificacionRepositoryProjection(final UUID id, final String tipoIdentificacion, final String nombre,
                                                  final Boolean admiteLetras, final Integer longitudMinima,
                                                  final Integer longitudMaxima) {
        this.id = id;
        this.tipoIdentificacion = tipoIdentificacion;
        this.nombre = nombre;
        this.admiteLetras = admiteLetras;
        this.longitudMinima = longitudMinima;
        this.longitudMaxima = longitudMaxima;
    }

    public UUID getId() {
        return id;
    }

    public String getTipoIdentificacion() {
        return tipoIdentificacion;
    }

    public String getNombre() {
        return nombre;
    }

    public Boolean getAdmiteLetras() {
        return admiteLetras;
    }

    public Integer getLongitudMinima() {
        return longitudMinima;
    }

    public Integer getLongitudMaxima() {
        return longitudMaxima;
    }
}
