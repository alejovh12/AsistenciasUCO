package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.grupo.request;

import co.edu.uco.asistenciasuco.application.features.common.dto.PersonaIdentificadaDatos;
import java.util.UUID;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.BeanValidationPatterns;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.HttpValidationMessages;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request HTTP para registrar estudiante en un grupo.
 */
public final class RegistrarEstudianteRequest extends PersonaIdentificadaDatos {

    private UUID idPrograma;   // CULM-001 B2NM (S3): opcional; EST_005 si el grupo tiene varios programas y no se envia
    private UUID estudianteId;

    @Size(max = 100, message = "El correo puede tener máximo 100 caracteres.")
    @Pattern(regexp = BeanValidationPatterns.EMAIL_OR_BLANK, message = HttpValidationMessages.INVALID_EMAIL)
    private String correo;

    public UUID getIdPrograma() {
        return idPrograma;
    }

    public void setIdPrograma(final UUID idPrograma) {
        this.idPrograma = idPrograma;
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

}
