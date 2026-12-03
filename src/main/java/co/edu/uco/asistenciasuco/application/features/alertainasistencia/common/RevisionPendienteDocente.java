package co.edu.uco.asistenciasuco.application.features.alertainasistencia.common;

import java.util.UUID;

/**
 * E2E H-19: revision de cancelacion que espera la decision del docente titular (nueva o reabierta tras un rechazo del coordinador).
 * Solo identifica el caso y a quien se avisa; el contexto del aviso lo da {@code usp_consultar_destinatarios_revision_cancelacion}.
 */
public record RevisionPendienteDocente(UUID idRevision, UUID idUsuarioDocente, UUID idEstudianteGrupo, UUID idGrupo) {
}
