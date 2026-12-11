package co.edu.uco.asistenciasuco.application.features.grupo.registrarestudianteengrupo.primaryports.dto;

import co.edu.uco.asistenciasuco.application.features.common.dto.PersonaIdentificadaDatos;
import java.util.UUID;

/**
 * DTO de entrada para registrar un estudiante en un grupo.
 */
public final class RegistrarEstudianteDTO extends PersonaIdentificadaDatos {

    private UUID estudianteId;
    private String correo;
    private UUID grupoId;
    private UUID usuarioEjecutor;
    private UUID idPrograma;   // CULM-001 B2NM (S3): obligatorio solo si el grupo tiene varios programas

    public RegistrarEstudianteDTO() {
        super();
    }

    public RegistrarEstudianteDTO(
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
        this(null, tipoIdentificacionId, numeroIdentificacion, primerApellido, segundoApellido, primerNombre, segundoNombre, correo, grupoId, usuarioEjecutor);
    }

    public RegistrarEstudianteDTO(
            final UUID estudianteId,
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
        setEstudianteId(estudianteId);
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

    public UUID getEstudianteId() {
        return estudianteId;
    }

    public void setEstudianteId(final UUID estudianteId) {
        this.estudianteId = estudianteId;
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

    public UUID getIdPrograma() {
        return idPrograma;
    }

    public void setIdPrograma(final UUID idPrograma) {
        this.idPrograma = idPrograma;
    }

    public UUID getUsuarioEjecutor() {
        return usuarioEjecutor;
    }

    public void setUsuarioEjecutor(final UUID usuarioEjecutor) {
        this.usuarioEjecutor = usuarioEjecutor;
    }
}
