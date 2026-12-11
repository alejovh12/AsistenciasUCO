package co.edu.uco.asistenciasuco.application.secondaryports.repository.dto;

import co.edu.uco.asistenciasuco.application.features.common.dto.PersonaIdentificadaDatos;
import java.util.UUID;

/**
 * DTO del puerto secundario para registrar un estudiante en un grupo.
 */
public final class RegistrarEstudianteRepositoryDTO extends PersonaIdentificadaDatos {

    private String correo;
    private UUID grupoId;
    private UUID usuarioEjecutor;

    private UUID idPrograma;   // CULM-001 B2NM (S3)

    public UUID getIdPrograma() {
        return idPrograma;
    }

    public void setIdPrograma(final UUID idPrograma) {
        this.idPrograma = idPrograma;
    }

    public RegistrarEstudianteRepositoryDTO() {
        super();
    }

    public RegistrarEstudianteRepositoryDTO(
            final UUID tipoIdentificacionId,
            final String numeroIdentificacion,
            final String primerApellido,
            final String segundoApellido,
            final String primerNombre,
            final String segundoNombre,
            final String correo,
            final UUID grupoId,
            final UUID usuarioEjecutor
    ) {
        setTipoIdentificacionId(tipoIdentificacionId);
        setNumeroIdentificacion(numeroIdentificacion);
        setPrimerApellido(primerApellido);
        setSegundoApellido(segundoApellido);
        setPrimerNombre(primerNombre);
        setSegundoNombre(segundoNombre);
        setCorreo(correo);
        setGrupoId(grupoId);
        setUsuarioEjecutor(usuarioEjecutor);
    }

    public String getCorreo() {
        return correo;
    }

    public void setCorreo(final String correo) {
        this.correo = correo;
    }

    public UUID getGrupoId() {
        return grupoId;
    }

    public void setGrupoId(final UUID grupoId) {
        this.grupoId = grupoId;
    }

    public UUID getUsuarioEjecutor() {
        return usuarioEjecutor;
    }

    public void setUsuarioEjecutor(final UUID usuarioEjecutor) {
        this.usuarioEjecutor = usuarioEjecutor;
    }
}
