package co.edu.uco.asistenciasuco.application.features.admin.admitirestudiante.primaryports.dto;

import java.util.UUID;

/**
 * Respuesta 201 de la admision (CULM-001 D.4). {@code estadoCuenta}: ACTIVA | PENDIENTE_VERIFICACION |
 * PENDIENTE_SINCRONIZACION; {@code nombreEstadoCuenta} (E2E H-53) es la etiqueta institucional de ese estado, leida del catalogo de mensajes
 * ({@code CTA_001..CTA_003}), lista para mostrar; {@code null} si el catalogo no la tiene. {@code cuentaReparada} es true cuando la persona ya
 * estaba admitida y se creo su cuenta faltante.
 */
public record AdmisionEstudianteDTO(
        UUID idEstudiante,
        UUID idUsuario,
        boolean esUsuarioNuevo,
        String estadoCuenta,
        boolean cuentaReparada,
        String nombreEstadoCuenta
) {

    /** Sin etiqueta institucional del estado de la cuenta. */
    public AdmisionEstudianteDTO(final UUID idEstudiante, final UUID idUsuario, final boolean esUsuarioNuevo,
                                 final String estadoCuenta, final boolean cuentaReparada) {
        this(idEstudiante, idUsuario, esUsuarioNuevo, estadoCuenta, cuentaReparada, null);
    }
}
