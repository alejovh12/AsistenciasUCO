package co.edu.uco.asistenciasuco.application.features.admin.creardecano.usecase.domain;

import co.edu.uco.asistenciasuco.application.features.common.dto.PersonaIdentificadaDomain;
import java.util.UUID;

/**
 * Dominio de la operacion crear decano.
 */
public final class CrearDecanoDomain extends PersonaIdentificadaDomain {

    private final UUID idFacultad;
    private final UUID usuarioEjecutor;
    private final FacultadNuevaDomain facultadNueva;

    public CrearDecanoDomain(
            final UUID tipoIdentificacionId,
            final String numeroIdentificacion,
            final String primerNombre,
            final String segundoNombre,
            final String primerApellido,
            final String segundoApellido,
            final String correo,
            final UUID idFacultad,
            final UUID usuarioEjecutor
    ) {
        this(tipoIdentificacionId, numeroIdentificacion, primerNombre, segundoNombre, primerApellido, segundoApellido,
                correo, idFacultad, usuarioEjecutor, null);
    }

    public CrearDecanoDomain(
            final UUID tipoIdentificacionId,
            final String numeroIdentificacion,
            final String primerNombre,
            final String segundoNombre,
            final String primerApellido,
            final String segundoApellido,
            final String correo,
            final UUID idFacultad,
            final UUID usuarioEjecutor,
            final FacultadNuevaDomain facultadNueva
    ) {
        super(tipoIdentificacionId, numeroIdentificacion, primerNombre, segundoNombre, primerApellido, segundoApellido, correo);
        this.idFacultad = idFacultad;
        this.usuarioEjecutor = usuarioEjecutor;
        this.facultadNueva = facultadNueva;
    }

    public UUID getIdFacultad() {
        return idFacultad;
    }

    public UUID getUsuarioEjecutor() {
        return usuarioEjecutor;
    }

    public FacultadNuevaDomain getFacultadNueva() {
        return facultadNueva;
    }
}
