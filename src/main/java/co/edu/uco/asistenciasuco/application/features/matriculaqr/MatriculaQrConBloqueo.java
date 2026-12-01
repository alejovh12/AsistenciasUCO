package co.edu.uco.asistenciasuco.application.features.matriculaqr;

import co.edu.uco.asistenciasuco.application.features.matriculaqr.primaryports.MatricularEstudianteAutenticadoInputPort;
import co.edu.uco.asistenciasuco.application.features.matriculaqr.primaryports.ValidarTokenMatriculaInputPort;

import java.util.Objects;

/**
 * E2E-C (H-41): envoltorios de los dos puertos de entrada que reciben el codigo de matricula de un estudiante CON sesion
 * ({@code POST /estudiante/matricula-qr/validar} y {@code /estudiante/matricular-grupo}). Aplican {@link MatriculaQrIntentosPolicy}
 * (bloqueo tras N codigos invalidos por usuario) y delegan en el caso de uso. La validacion anonima (sin usuario) no pasa por aqui:
 * la limita por IP el filtro publico.
 */
public final class MatriculaQrConBloqueo {

    private MatriculaQrConBloqueo() {
    }

    /** Validar el codigo: con usuario autenticado cuenta los fallos; sin usuario delega tal cual. */
    public static ValidarTokenMatriculaInputPort validar(
            final ValidarTokenMatriculaInputPort delegado,
            final MatriculaQrIntentosPolicy intentos
    ) {
        Objects.requireNonNull(delegado, "ValidarTokenMatriculaInputPort es obligatorio.");
        Objects.requireNonNull(intentos, "MatriculaQrIntentosPolicy es obligatoria.");
        return comando -> comando.idUsuario() == null
                ? delegado.execute(comando)
                : intentos.ejecutar(comando.idUsuario(), () -> delegado.execute(comando));
    }

    /** Matricular con el codigo: cuenta los fallos del usuario ejecutor. */
    public static MatricularEstudianteAutenticadoInputPort matricular(
            final MatricularEstudianteAutenticadoInputPort delegado,
            final MatriculaQrIntentosPolicy intentos
    ) {
        Objects.requireNonNull(delegado, "MatricularEstudianteAutenticadoInputPort es obligatorio.");
        Objects.requireNonNull(intentos, "MatriculaQrIntentosPolicy es obligatoria.");
        return comando -> intentos.ejecutar(comando.usuarioEjecutor(), () -> delegado.execute(comando));
    }
}
