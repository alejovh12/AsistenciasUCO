package co.edu.uco.asistenciasuco.application.features.common.dto;

import java.util.UUID;

/**
 * Datos de identidad de una persona que comparten los dominios de alta (decano, coordinador).
 */
public abstract class PersonaIdentificadaDomain {

    private final UUID tipoIdentificacionId;
    private final String numeroIdentificacion;
    private final String primerNombre;
    private final String segundoNombre;
    private final String primerApellido;
    private final String segundoApellido;
    private final String correo;

    protected PersonaIdentificadaDomain(
            final UUID tipoIdentificacionId,
            final String numeroIdentificacion,
            final String primerNombre,
            final String segundoNombre,
            final String primerApellido,
            final String segundoApellido,
            final String correo
    ) {
        this.tipoIdentificacionId = tipoIdentificacionId;
        this.numeroIdentificacion = numeroIdentificacion;
        this.primerNombre = primerNombre;
        this.segundoNombre = segundoNombre;
        this.primerApellido = primerApellido;
        this.segundoApellido = segundoApellido;
        this.correo = correo;
    }

    public UUID getTipoIdentificacionId() {
        return tipoIdentificacionId;
    }

    public String getNumeroIdentificacion() {
        return numeroIdentificacion;
    }

    public String getPrimerNombre() {
        return primerNombre;
    }

    public String getSegundoNombre() {
        return segundoNombre;
    }

    public String getPrimerApellido() {
        return primerApellido;
    }

    public String getSegundoApellido() {
        return segundoApellido;
    }

    public String getCorreo() {
        return correo;
    }
}
