package co.edu.uco.asistenciasuco.application.features.usuario.verificarcorreo.primaryports.interactor;

import co.edu.uco.asistenciasuco.application.features.usuario.verificarcorreo.primaryports.VerificarCorreoInputPort;
import co.edu.uco.asistenciasuco.application.features.usuario.verificarcorreo.primaryports.dto.VerificacionCorreoResultadoDTO;
import co.edu.uco.asistenciasuco.application.features.usuario.verificarcorreo.usecase.VerificarCorreoUseCase;

import co.edu.uco.asistenciasuco.application.features.usuario.verificarcorreo.usecase.domain.VerificacionCorreoResultado;

import java.util.Objects;

public final class VerificarCorreoInteractor implements VerificarCorreoInputPort {

    private final VerificarCorreoUseCase useCase;

    public VerificarCorreoInteractor(final VerificarCorreoUseCase useCase) {
        this.useCase = Objects.requireNonNull(useCase, "El caso de uso es obligatorio.");
    }

    @Override
    public VerificacionCorreoResultadoDTO execute(final String token, final String contrasena) {
        final VerificacionCorreoResultado resultado = useCase.execute(token, contrasena);
        return new VerificacionCorreoResultadoDTO(resultado.mensaje(), resultado.correoAcceso());
    }

    @Override
    public boolean esEnlaceVigente(final String token) {
        return useCase.esEnlaceVigente(token);
    }
}
