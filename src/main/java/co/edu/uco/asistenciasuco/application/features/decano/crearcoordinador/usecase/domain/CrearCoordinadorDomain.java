package co.edu.uco.asistenciasuco.application.features.decano.crearcoordinador.usecase.domain;

import co.edu.uco.asistenciasuco.application.features.common.dto.PersonaIdentificadaDomain;
import java.util.UUID;

/**
 * Dominio de la operacion crear coordinador.
 */
public final class CrearCoordinadorDomain extends PersonaIdentificadaDomain {

    private final UUID idPrograma;
    private final UUID usuario;
    private final ProgramaNuevoDomain programaNuevo;

    public CrearCoordinadorDomain(
            final UUID tipoIdentificacionId,
            final String numeroIdentificacion,
            final String primerNombre,
            final String segundoNombre,
            final String primerApellido,
            final String segundoApellido,
            final String correo,
            final UUID idPrograma,
            final UUID usuario
    ) {
        this(tipoIdentificacionId, numeroIdentificacion, primerNombre, segundoNombre, primerApellido, segundoApellido, correo,
                idPrograma, usuario, null);
    }

    public CrearCoordinadorDomain(
            final UUID tipoIdentificacionId,
            final String numeroIdentificacion,
            final String primerNombre,
            final String segundoNombre,
            final String primerApellido,
            final String segundoApellido,
            final String correo,
            final UUID idPrograma,
            final UUID usuario,
            final ProgramaNuevoDomain programaNuevo
    ) {
        super(tipoIdentificacionId, numeroIdentificacion, primerNombre, segundoNombre, primerApellido, segundoApellido, correo);
        this.idPrograma = idPrograma;
        this.usuario = usuario;
        this.programaNuevo = programaNuevo;
    }

    public CrearCoordinadorDomain(
            final String numeroIdentificacion,
            final String primerNombre,
            final String segundoNombre,
            final String primerApellido,
            final String segundoApellido,
            final String correo,
            final UUID idPrograma,
            final UUID usuario
    ) {
        this(null, numeroIdentificacion, primerNombre, segundoNombre, primerApellido, segundoApellido, correo, idPrograma, usuario);
    }

    public UUID getIdPrograma() {
        return idPrograma;
    }

    public UUID getUsuario() {
        return usuario;
    }

    public ProgramaNuevoDomain getProgramaNuevo() {
        return programaNuevo;
    }
}
