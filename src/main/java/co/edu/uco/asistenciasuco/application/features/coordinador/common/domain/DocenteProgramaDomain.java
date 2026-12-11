package co.edu.uco.asistenciasuco.application.features.coordinador.common.domain;

import java.time.Instant;
import java.util.UUID;

public record DocenteProgramaDomain(
        UUID idDocentePrograma,
        UUID idDocente,
        UUID idUsuario,
        String codigoTipoIdentificacion,
        String numeroIdentificacion,
        String primerNombre,
        String segundoNombre,
        String primerApellido,
        String segundoApellido,
        String nombreCompleto,
        String correo,
        Instant fechaVinculacionUtc,
        int totalGruposPrograma,
        boolean estaActivo
) {
}
